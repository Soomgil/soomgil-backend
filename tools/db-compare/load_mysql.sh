#!/bin/sh
# 측정용 MySQL을 비우고 마이그레이션 SQL을 순서대로 적용한다. 첫 오류에서 멈춘다.
# 적용하는 동안에만 디스크 동기화를 완화하고, 끝나면 기본값(1/1)으로 되돌린다.
set -eu
export MSYS_NO_PATHCONV=1 MYSQL_PWD=bench-only
C=${MYSQL_CONTAINER:-soomgil-db-compare-mysql-1}
DIR=$(cd "$(dirname "$0")/../../src/main/resources/db/migration" && (pwd -W 2>/dev/null || pwd))
docker exec "$C" rm -rf /tmp/mig; docker cp -q "$DIR" "$C:/tmp/mig"
docker exec -e MYSQL_PWD "$C" sh -euc '
q() { mysql -uroot --default-character-set=utf8mb4 "$@"; }
trap "q -e \"set global sync_binlog=1; set global innodb_flush_log_at_trx_commit=1\"" EXIT
q -e "set global sync_binlog=0; set global innodb_flush_log_at_trx_commit=2"
q -N -e "select concat(\"drop database if exists \`\", schema_name, \"\`;\") from information_schema.schemata where schema_name not in (\"mysql\",\"sys\",\"information_schema\",\"performance_schema\")" > /tmp/drop.sql
{ echo "set foreign_key_checks=0;"; cat /tmp/drop.sql; echo "create database soomgil;"; } | q
for f in $(ls /tmp/mig/V*.sql | sort -V); do s=$(date +%s); q --init-command="set autocommit=0" soomgil -e "source $f; commit;"; echo "$(basename $f) $(( $(date +%s)-s ))s"; done'
