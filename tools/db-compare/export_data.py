"""PostgreSQL 테이블 데이터를 MySQL INSERT 문으로 내보낸다.

사용: python export_data.py <PostgreSQL DB 이름> <schema.table>[,...] > out.sql
측정용 컨테이너의 COPY 출력을 읽으므로 별도 드라이버가 필요 없다.
"""
import io, json, os, re, subprocess, sys

CONTAINER = os.environ.get("PG_CONTAINER", "soomgil-db-compare-pg-1")
db, wanted = sys.argv[1], sys.argv[2].split(",")
BATCH = 500
PARENT_FIRST = {"preference.preference_tags": "parent_tag_id nulls first, "}  # 자기 참조 외래 키

def psql(sql):
    proc = subprocess.Popen(["docker", "exec", CONTAINER, "psql", "-U", "soomgil", "-d", db, "-XAtq", "-c", sql],
                            stdout=subprocess.PIPE)
    proc.stdout = io.TextIOWrapper(proc.stdout, encoding="utf8", newline="\n")
    return proc

ESC = {"\\": "\\", "b": "\b", "f": "\f", "n": "\n", "r": "\r", "t": "\t", "v": "\v"}
def unescape(v): return re.sub(r"\\(.)", lambda m: ESC[m[1]], v) if "\\" in v else v
def quote(v): return "'" + v.replace("\\", "\\\\").replace("'", "''").replace("\n", "\\n").replace("\r", "\\r").replace("\0", "") + "'"

def literal(v, kind):
    if v == "\\N": return "NULL"
    if kind == "uuid": return "0x" + v.replace("-", "")
    if kind == "boolean": return "TRUE" if v == "t" else "FALSE"
    if kind in ("integer", "bigint", "smallint", "numeric", "double precision"): return v
    if kind == "timestamp with time zone": return "'" + v.removesuffix("+00") + "'"
    return quote(unescape(v))

out = open(sys.stdout.fileno(), "w", encoding="utf8", newline="\n", closefd=False)
for name in wanted:
    s, t = name.split(".")
    cols = json.loads(psql(f"select json_agg(json_build_array(column_name, data_type) order by ordinal_position) from information_schema.columns where table_schema='{s}' and table_name='{t}'").stdout.read())
    pk = psql(f"select string_agg(quote_ident(a.attname), ',' order by k.n) from pg_constraint c, unnest(c.conkey) with ordinality k(att, n), pg_attribute a where c.contype='p' and c.conrelid='{s}.{t}'::regclass and a.attrelid=c.conrelid and a.attnum=k.att").stdout.read().strip()
    names = ",".join(f'"{c}"' for c, _ in cols)
    proc = psql(f"set timezone='UTC'; copy (select {names} from {s}.{t} order by {PARENT_FIRST.get(name, "")}{pk}) to stdout")
    head, rows, total = f"INSERT INTO {s}.{t} ({', '.join(f'`{c}`' for c, _ in cols)}) VALUES\n", [], 0
    for line in proc.stdout:
        rows.append("(" + ",".join(literal(v, k) for v, (_, k) in zip(line.rstrip("\n").split("\t"), cols, strict=True)) + ")")
        if len(rows) == BATCH:
            out.write(head + ",\n".join(rows) + ";\n"); total += len(rows); rows = []
    if rows: out.write(head + ",\n".join(rows) + ";\n"); total += len(rows)
    if proc.wait(): sys.exit(f"{name}: psql 실패")
    print(name, total, file=sys.stderr)
out.flush()
