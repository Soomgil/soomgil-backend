# PostgreSQL → MySQL 비교 환경

숨길 백엔드를 MySQL 8.4로 옮기면서 **같은 데이터, 같은 자원**으로 두 DB를 비교하려고 만든 도구입니다.
개발용 DB와 포트, 볼륨을 공유하지 않습니다.

## 실행

```bash
docker compose -f tools/db-compare/compose.yaml up -d
```

| 컨테이너 | 주소 | 용도 |
| --- | --- | --- |
| `pg` | 127.0.0.1:15432 | 기준 PostgreSQL (`soomgil_bench`: 시드 + 채팅 50만 건) |
| `mysql` | 127.0.0.1:13307 | 성능 측정용 MySQL. 디스크 동기화 기본값(1/1) |
| `mysql-scratch` | 127.0.0.1:13308 | 메모리에만 두는 확인용 MySQL. **성능 측정에 쓰지 않는다** |

성능 측정 (시나리오마다 1.5초 예열 후 측정, 기본 4스레드 4초):

```bash
java -cp <JDBC 드라이버 jar> tools/db-compare/Bench.java "jdbc:mysql://127.0.0.1:13307/soomgil?connectionTimeZone=UTC&connectionCollation=utf8mb4_0900_bin" root bench-only tools/db-compare/scenarios/mysql.sql
```

두 버전 앱을 함께 띄운 뒤 응답 비교 (쓰기 비교는 데이터를 바꾸므로 일회용 DB에서만):

```bash
python tools/db-compare/compare_api.py http://127.0.0.1:18080 http://127.0.0.1:18081 demo1@soomgil.app,demo2@soomgil.app <데모 비밀번호>
python tools/db-compare/compare_writes.py http://127.0.0.1:18080 http://127.0.0.1:18081 <데모 비밀번호>
python tools/db-compare/compare_concurrency.py http://127.0.0.1:18080 http://127.0.0.1:18081 <데모 비밀번호>
```

`compare_api.py`는 환경 변수 `UNORDERED=1`을 주면 목록 순서를 무시합니다. `compare_concurrency.py`는 같은 요청을 동시에 보내 잠금과 중복 처리를 비교합니다.

MySQL 튜닝 실험은 `run.ps1`로 실행하고, 기록지는 `experiments/`에 둡니다. 측정 결과는 `results/`에 둡니다.

## 튜닝 전 결과

4스레드, 시나리오마다 4초, 1회 측정. 단위 ms. 실행 계획은 `results/02-mysql-explain.txt`에 있습니다.

| 쿼리 | PostgreSQL p50 / p95 | MySQL p50 / p95 | MySQL 실행 계획 |
| --- | --- | --- | --- |
| 장소 키워드 검색 | 68.79 / 79.82 | 57.82 / 67.83 | 앞 와일드카드 `LIKE`라 표 전체를 읽음 |
| 장소 검색 건수 | 69.11 / 83.39 | 56.14 / 71.45 | 위와 같음 |
| 지역 추천(코드 문자열 변환) | 13.39 / 15.37 | 31.89 / 39.53 | 컬럼을 문자열로 변환해 표 전체를 읽음 |
| 서울 지도 범위 조회 | 8.73 / 11.71 | 23.73 / 30.89 | 표 전체를 읽음 |
| 채팅 첫 페이지 | 1.05 / 1.32 | 1.19 / 1.59 | 인덱스를 거꾸로 50건만 읽음 |
| 채팅 5만 건 뒤 페이지 | 53.47 / 63.85 | 183.51 / 208.63 | 인덱스로 50,050건의 행을 찾아 읽고 50,000건을 버림 |

쿼리는 앱의 SQL을 단순하게 줄인 것이라 API 응답 시간과는 다릅니다. PC 한 대에서 한 번씩 잰 값이므로 두 DB의 우열이 아니라 **같은 DB의 개선 전후 비교**에 씁니다.

## 옮기면서 달라진 것

| PostgreSQL | MySQL | 이유 |
| --- | --- | --- |
| `uuid` | `BINARY(16)` + `UuidTypeHandler` | 문자열 36바이트 대신 16바이트. InnoDB는 보조 인덱스마다 기본 키를 함께 저장한다 |
| 기본 격리 수준 READ COMMITTED | MySQL 기본값은 REPEATABLE READ라 READ COMMITTED로 맞춤 | `DB_TRANSACTION_ISOLATION`으로 바꿔 실험할 수 있다 |
| 부분 유니크 인덱스 `WHERE deleted_at IS NULL` | 함수 기반 유니크 인덱스 `(CASE WHEN … THEN col END)` | MySQL에는 부분 인덱스가 없고, 유니크 인덱스는 NULL 중복을 허용한다 |
| `UPDATE … RETURNING` | `UPDATE` 후 같은 트랜잭션에서 `SELECT` | 갱신한 행의 잠금을 커밋까지 쥐고 있어 다른 요청이 끼어들지 못한다 |
| `ON CONFLICT DO NOTHING` | `ON DUPLICATE KEY UPDATE col = col` 또는 중복 예외 처리 | `INSERT IGNORE`는 외래 키, 길이 초과 오류까지 숨긴다 |
| `ON CONFLICT DO UPDATE` | `ON DUPLICATE KEY UPDATE` | 대입이 왼쪽부터 반영된다. 앞에서 바꾼 컬럼을 뒤에서 읽으면 새 값이 보인다 |
| `pg_advisory_xact_lock` | 키 행을 먼저 넣어 배타 잠금 | `GET_LOCK`은 커밋해도 풀리지 않는다 |
| `now()` | `NOW(6)` | MySQL `NOW()`는 초 단위다 |
| `a \|\| b` | `CONCAT(a, b)` | MySQL에서 `\|\|`는 기본적으로 OR다 |

기존 코드에서 함께 드러난 것:

- `ORDER BY`가 없는 목록(투표 스티커, 체크리스트 멤버 상태)과 동점 기준이 없는 목록(인기 장소)은 DB에 따라 순서가 달라졌다. 정렬 기준을 명시했다.
- 원래 PostgreSQL 버전의 `GET /places/region-viewport`는 시도 전체 코드(예: `5000000000`)에서 500이 난다. `? IS NULL` 파라미터의 자료형을 정하지 못해서다. MySQL 버전에서는 나지 않는다.
- 같은 일차 번호로 날짜를 추가하면 두 버전 모두 409가 아니라 500이 난다. 아직 고치지 않았다.
- `TripQueryMapper.findTripMemberThumbnails`는 SQL도 호출처도 없는 선언이다.

## 아직 PostgreSQL 전용인 것

`seeds/v2`의 데모 생성 스크립트, `tools/tourism_seed.py`, `tools/place-tagging`, `tools/jeju-tagging`. 전환 전 코드와 마이그레이션은 `backup/postgresql` 브랜치에 있고, 비교용 `pg` DB도 그 브랜치의 마이그레이션으로 만든다.
