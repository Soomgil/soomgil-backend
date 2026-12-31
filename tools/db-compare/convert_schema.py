"""PostgreSQL 최종 스키마(JSON)를 MySQL 8.4 DDL로 변환한다.

사용: python convert_schema.py pg_schema.json <출력 폴더>
PostgreSQL schema는 같은 이름의 MySQL database로 옮긴다. 그래서 `auth.users` 같은 SQL 표기를 그대로 쓸 수 있다.
"""
import json, re, sys
from collections import defaultdict

src, out = json.load(open(sys.argv[1], encoding="utf8")), sys.argv[2]
LONG = {"content", "summary", "error_message", "overview"}  # 64KB(TEXT)를 넘을 수 있는 본문·로그
# 인덱스가 걸린 text는 길이를 정해야 한다(InnoDB 키 최대 3072바이트).
INDEXED_TEXT = {
    ("kto_responses", "request_key"): "VARCHAR(2048) CHARACTER SET ascii COLLATE ascii_bin",
    ("*", "object_key"): "VARCHAR(512)",
    ("posts", "share_token_hash"): "VARCHAR(255)",
    ("trip_invites", "invite_token_hash"): "VARCHAR(255)",
}

def col_type(c):
    t, name, table = c["type"], c["c"], c["t"]
    if t == "text":
        for key in ((table, name), ("*", name)):
            if key in INDEXED_TEXT: return INDEXED_TEXT[key]
        return "MEDIUMTEXT" if name in LONG else "TEXT"
    m = re.fullmatch(r"character varying\((\d+)\)", t)
    if m: return f"VARCHAR({m[1]})"
    m = re.fullmatch(r"numeric(\(.+\))", t)
    if m: return "DECIMAL" + m[1]
    return {"uuid": "BINARY(16)", "timestamp with time zone": "DATETIME(6)", "integer": "INT", "bigint": "BIGINT",
            "smallint": "SMALLINT", "boolean": "BOOLEAN", "jsonb": "JSON", "date": "DATE", "double precision": "DOUBLE"}[t]

def default(c):
    d = c["d"]
    if c["id"] or (d and d.startswith("nextval(")): return " AUTO_INCREMENT"
    if d is None: return ""
    if d == "now()": return " DEFAULT CURRENT_TIMESTAMP(6)"
    if d == "gen_random_uuid()": return " DEFAULT (UUID_TO_BIN(UUID()))"
    if d.endswith("::jsonb"): return f" DEFAULT (CAST({d[:-7]} AS JSON))"
    d = re.sub(r"::(character varying|text)$", "", d)
    return f" DEFAULT ({d})" if col_type(c).endswith("TEXT") else f" DEFAULT {d}"

def expr(e):
    e = re.sub(r"(?:=|(<>)) (?:ANY|ALL) \(\(ARRAY\[(.*?)\]\)::text\[\]\)",
               lambda m: ("NOT IN (" if m[1] else "IN (") + m[2] + ")", e)
    e = re.sub(r"\((\w+) !~~\* ('[^']*')::text\)", r"(LOWER(\1) NOT LIKE \2)", e)
    e = re.sub(r"::(character varying|text|numeric)\b", "", e)
    assert "::" not in e and "~" not in e and "ARRAY" not in e, e
    return e

def split_cols(s): return [re.sub(r'"', "", x.strip()) for x in s.split(",")]

def index(ix, types):
    m = re.fullmatch(r"CREATE (UNIQUE )?INDEX (\S+) ON (\S+) USING btree \((.*?)\)( NULLS NOT DISTINCT)?(?: WHERE (.*))?", ix["def"])
    unique, name, _, cols, same_null, where = m.groups()
    cols = split_cols(cols.strip("()"))
    cols = [re.sub(r" NULLS (LAST|FIRST)", "", c) for c in cols]
    if same_null:
        # NULL끼리도 중복으로 보는 유니크 인덱스. 값이 비면 실제로 쓰지 않는 -1로 바꿔 비교한다.
        assert name == "itinerary_days_trip_group_day_unique", name
        cols[-1] = f"(COALESCE({cols[-1]}, -1))"
    if where and unique:
        # MySQL에는 부분 인덱스가 없다. 조건을 벗어난 행의 키를 NULL로 만들어 유니크 검사에서 제외한다.
        cols[0] = f"(CASE WHEN {expr(where)} THEN {cols[0]} END)"
    elif name == "idx_community_posts_public_feed":
        cols = ["visibility", "moderation_status", "deleted_at"] + cols
    for n, c in enumerate(cols):
        if types.get(c, "").endswith("TEXT"):
            assert not unique, f"{name}: 유니크 인덱스에 TEXT 컬럼 {c}"
            cols[n] = f"{c}(255)"  # TEXT는 앞부분만 인덱스에 넣을 수 있다.
    cols = [c if c.startswith("(") else re.sub(r"^(\w+)", r"`\1`", c) for c in cols]
    return f"  {'UNIQUE ' if unique else ''}KEY `{name}` ({', '.join(cols)})"

tables, cons, idx = defaultdict(list), defaultdict(list), defaultdict(list)
for c in src["cols"]: tables[(c["s"], c["t"])].append(c)
for c in src["cons"]: cons[(c["s"], c["t"])].append(c)
for i in src["idx"]: idx[(i["s"], i["t"])].append(i)

ddl = ["-- PostgreSQL V1~V62를 적용한 최종 스키마를 MySQL 8.4로 옮긴 기준 스키마.",
       "-- uuid는 BINARY(16), timestamptz는 UTC로 저장하는 DATETIME(6), jsonb는 JSON으로 바꿨다.",
       "-- utf8mb4_0900_bin은 기존 DB처럼 대소문자를 구분하고 코드 포인트 순서로 정렬한다.", ""]
fks = ["-- 테이블 생성 순서와 무관하게 만들기 위해 외래 키를 마지막에 추가한다.", ""]
schema = None
for (s, t), columns in tables.items():
    if s != schema:
        ddl += [f"CREATE DATABASE IF NOT EXISTS `{s}` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;", ""]
        schema = s
    lines = [f"  `{c['c']}` {col_type(c)}{' NOT NULL' if c['nn'] else ' NULL'}{default(c)}" for c in columns]
    for k in sorted(cons[(s, t)], key=lambda k: "puc".find(k["k"])):
        if k["k"] == "p": lines.append("  PRIMARY KEY (" + ", ".join(f"`{c}`" for c in split_cols(k["def"][13:-1])) + ")")
        elif k["k"] == "u":
            for c in split_cols(k["def"][8:-1]):
                assert not next(col_type(x) for x in columns if x["c"] == c).endswith("TEXT"), (t, c)
            lines.append(f"  UNIQUE KEY `{k['name']}` (" + ", ".join(f"`{c}`" for c in split_cols(k["def"][8:-1])) + ")")
        elif k["k"] == "c": lines.append(f"  CONSTRAINT `{k['name']}` CHECK {expr(k['def'][6:])}")
    lines += [index(i, {c["c"]: col_type(c) for c in columns}) for i in idx[(s, t)]]
    ddl += [f"CREATE TABLE `{s}`.`{t}` (", ",\n".join(lines), ") ENGINE = InnoDB;", ""]
    keys = []
    for k in cons[(s, t)]:
        if k["k"] != "f": continue
        m = re.fullmatch(r"FOREIGN KEY \((.*?)\) REFERENCES (\S+)\.(\S+?)\((.*?)\)(.*)", k["def"])
        keys.append(f"  ADD CONSTRAINT `{k['name']}` FOREIGN KEY ({m[1]}) REFERENCES `{m[2]}`.`{m[3]}` ({m[4]}){m[5]}")
    if keys: fks += [f"ALTER TABLE `{s}`.`{t}`", ",\n".join(keys) + ";", ""]

open(f"{out}/V1__create_schema.sql", "w", encoding="utf8", newline="\n").write("\n".join(ddl))
open(f"{out}/V2__add_foreign_keys.sql", "w", encoding="utf8", newline="\n").write("\n".join(fks))
print(len(tables), "tables")
