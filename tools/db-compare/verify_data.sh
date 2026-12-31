#!/bin/sh
# 두 DB의 모든 테이블 행 수와 시드 테이블의 내용 해시를 비교한다. 사용: sh verify_data.sh <PG DB> <MySQL 컨테이너>
set -eu
export MSYS_NO_PATHCONV=1; T=${TMPDIR:-/tmp}
PG="docker exec -i soomgil-db-compare-pg-1 psql -U soomgil -d $1 -XAtq"
MY="docker exec -i -e MYSQL_PWD=bench-only $2 mysql -uroot -N --raw --default-character-set=utf8mb4"
$PG -c "select format('select %L, count(*) from %I.%I;', schemaname||'.'||tablename, schemaname, tablename) from pg_tables where schemaname not in ('pg_catalog','information_schema','public') order by 1" > "$T/count.sql"
$PG < "$T/count.sql" | tr '|' '\t' | tr -d '\r' > "$T/pg.count" &
tr -d '\r' < "$T/count.sql" | $MY | tr -d '\r' > "$T/my.count" & wait
echo "테이블 $(wc -l < "$T/pg.count")개 행 수 비교"; diff "$T/pg.count" "$T/my.count" && echo "행 수 일치"
{ $PG <<'S'
set timezone='UTC';
select 'attractions', md5(string_agg(md5(concat_ws('|', no, content_id, title, content_type_id, area_code, si_gun_gu_code, first_image1, first_image2, tel, addr1, addr2, homepage, overview, to_char(source_modified_at,'YYYY-MM-DD HH24:MI:SS.US'))), '' order by no)) from tourism_source.attractions;
select 'legal_regions', md5(string_agg(md5(concat_ws('|', code, name, full_name, level, parent_code, raw_status)), '' order by code)) from geo.legal_regions;
select 'enrichments', md5(string_agg(md5(concat_ws('|', id, external_place_id, source_hash, status, to_char(enriched_at,'YYYY-MM-DD HH24:MI:SS.US'))), '' order by id)) from preference.place_tag_enrichments;
select 'enrichment_tags', md5(string_agg(md5(concat_ws('|', enrichment_id, tag_id, confidence, weight, selection_score, rank_order, rationale)), '' order by enrichment_id, tag_id)) from preference.place_tag_enrichment_tags;
select 'candidates', md5(string_agg(md5(concat_ws('|', id, candidate_code, confidence, weight, selection_score, status, rationale)), '' order by id)) from preference.place_tag_enrichment_candidates;
S
} | tr '|' '\t' | tr -d '\r' > "$T/pg.hash" &
$MY > "$T/my.hash.raw" <<'S' &
set session group_concat_max_len=33554432;
select 'attractions', md5(group_concat(md5(concat_ws('|', no, content_id, title, content_type_id, area_code, si_gun_gu_code, first_image1, first_image2, tel, addr1, addr2, homepage, overview, date_format(source_modified_at,'%Y-%m-%d %H:%i:%s.%f'))) order by no separator '')) from tourism_source.attractions;
select 'legal_regions', md5(group_concat(md5(concat_ws('|', code, name, full_name, level, parent_code, raw_status)) order by code separator '')) from geo.legal_regions;
select 'enrichments', md5(group_concat(md5(concat_ws('|', bin_to_uuid(id), external_place_id, source_hash, status, date_format(enriched_at,'%Y-%m-%d %H:%i:%s.%f'))) order by id separator '')) from preference.place_tag_enrichments;
select 'enrichment_tags', md5(group_concat(md5(concat_ws('|', bin_to_uuid(enrichment_id), bin_to_uuid(tag_id), confidence, weight, selection_score, rank_order, rationale)) order by enrichment_id, tag_id separator '')) from preference.place_tag_enrichment_tags;
select 'candidates', md5(group_concat(md5(concat_ws('|', bin_to_uuid(id), candidate_code, confidence, weight, selection_score, status, rationale)) order by id separator '')) from preference.place_tag_enrichment_candidates;
S
wait; tr -d '\r' < "$T/my.hash.raw" > "$T/my.hash"; diff "$T/pg.hash" "$T/my.hash" && echo "내용 해시 일치" && cat "$T/my.hash"
