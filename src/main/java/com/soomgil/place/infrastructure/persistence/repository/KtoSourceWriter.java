package com.soomgil.place.infrastructure.persistence.repository;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 수집한 KTO 목록·공통 정보·사진을 검색 가능한 기존 원천 테이블에 반영한다. */
@Repository
public class KtoSourceWriter {
    private final JdbcTemplate jdbc;
    private static final Map<Integer,String> TYPES = Map.of(12,"관광지",14,"문화시설",15,"축제·공연·행사",25,"여행코스",28,"레포츠",32,"숙박",38,"쇼핑",39,"음식점");
    public KtoSourceWriter(JdbcTemplate jdbc) { this.jdbc=jdbc; }

    /** 원천 수정 시각이 오래된 결과와 빈 필드는 기존의 정상 값을 지우지 않는다. */
    public void store(URI uri, JsonNode response) {
        JsonNode items=response.path("response").path("body").path("items").path("item");
        if (!items.isArray()) return;
        for (JsonNode item:items) {
            Integer id=integer(item,"contentid");
            if (id==null) id=parameterId(uri);
            if (id==null) continue;
            boolean stored=!jdbc.queryForList("SELECT no FROM tourism_source.attractions WHERE content_id=? FOR UPDATE",Integer.class,id).isEmpty();
            String title=text(item,"title");
            if (title!=null) {
                Integer type=integer(item,"contenttypeid");
                if (type!=null) jdbc.update("INSERT INTO tourism_source.contenttypes VALUES (?,?) ON DUPLICATE KEY UPDATE content_type_id=content_type_id",type,TYPES.getOrDefault(type,"기타"));
                Object[] values={title,type,integer(item,"areacode"),integer(item,"sigungucode"),image(item,"firstimage"),image(item,"firstimage2"),
                    number(item,"mapy"),number(item,"mapx"),text(item,"tel"),text(item,"addr1"),text(item,"addr2"),text(item,"overview"),modified(text(item,"modifiedtime"))};
                // 다른 서버가 먼저 저장했으면 그 행의 잠금을 기다린 뒤 아래 UPDATE에서 합친다.
                if (!stored) jdbc.update("""
                    INSERT INTO tourism_source.attractions(title,content_type_id,area_code,si_gun_gu_code,
                      first_image1,first_image2,latitude,longitude,tel,addr1,addr2,overview,source_modified_at,content_id)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                    ON DUPLICATE KEY UPDATE content_id=attractions.content_id
                    """,with(values,id));
                // upsert의 대입은 왼쪽부터 차례로 반영된다. 갱신 조건이 바뀐 값을 읽지 않도록 WHERE가 있는 UPDATE로 나눴다.
                jdbc.update("""
                    UPDATE tourism_source.attractions SET
                      title=?,content_type_id=coalesce(?,content_type_id),
                      area_code=coalesce(?,area_code),si_gun_gu_code=coalesce(?,si_gun_gu_code),
                      first_image1=coalesce(?,first_image1),first_image2=coalesce(?,first_image2),
                      latitude=coalesce(?,latitude),longitude=coalesce(?,longitude),
                      tel=coalesce(?,tel),addr1=coalesce(?,addr1),addr2=coalesce(?,addr2),
                      overview=coalesce(?,overview),source_modified_at=coalesce(?,source_modified_at),imported_at=NOW(6)
                    WHERE content_id=? AND (source_modified_at IS NULL OR ?>=source_modified_at
                       OR first_image1 LIKE 'https://picsum.photos/%')
                    """,with(values,id,values[values.length-1]));
                // 수정 시각이 없는 응답도 누락된 소개만 보완할 수 있다.
                jdbc.update("UPDATE tourism_source.attractions SET overview=? WHERE content_id=? AND nullif(overview,'') IS NULL",text(item,"overview"),id);
				if (image(item, "firstimage") != null) {
					jdbc.update("""
						DELETE image FROM tourism_source.attraction_images image
						JOIN tourism_source.attractions attraction ON attraction.no = image.attraction_no
						WHERE attraction.content_id = ?
						  AND image.public_url LIKE 'https://picsum.photos/%'
						""", id);
				}
            }
			String imageUrl=image(item,"originimgurl");
			if (imageUrl != null) {
                String license=text(item,"cpyrhtDivCd");
                if (!("Type1".equalsIgnoreCase(license) || "Type3".equalsIgnoreCase(license))) continue;
            }
			if (imageUrl==null) imageUrl=image(item,"firstimage");
			if (imageUrl!=null) {
                jdbc.update("""
                    INSERT INTO tourism_source.attraction_images(id,attraction_no,source_provider,source_type,original_url,public_url,display_order)
                    SELECT UUID_TO_BIN(?),a.no,'KTO','TOUR_API',?,?,100 FROM tourism_source.attractions a
                    WHERE a.content_id=? AND NOT EXISTS(SELECT 1 FROM tourism_source.attraction_images i WHERE i.attraction_no=a.no AND i.public_url=?)
					""",UUID.randomUUID().toString(),imageUrl,imageUrl,id,imageUrl);
            }
        }
    }
    private static Object[] with(Object[] values,Object... rest) {
        Object[] all=java.util.Arrays.copyOf(values,values.length+rest.length);
        System.arraycopy(rest,0,all,values.length,rest.length);
        return all;
    }
    private static String text(JsonNode n,String key) { String v=n.path(key).asText("").strip();return v.isEmpty()?null:v; }
	private static String image(JsonNode n, String key) {
		String value = text(n, key);
		if (value == null) return null;
		return value.startsWith("http://tong.visitkorea.or.kr/")
			? "https://" + value.substring("http://".length())
			: value;
	}
    private static Integer integer(JsonNode n,String key) { try{return Integer.valueOf(text(n,key));}catch(Exception e){return null;} }
    private static Double number(JsonNode n,String key) { try{return Double.valueOf(text(n,key));}catch(Exception e){return null;} }
    private static OffsetDateTime modified(String value) { try{return LocalDateTime.parse(value,DateTimeFormatter.ofPattern("yyyyMMddHHmmss")).atOffset(ZoneOffset.ofHours(9));}catch(Exception e){return null;} }
    private static Integer parameterId(URI uri) {
        for(String param:(uri.getRawQuery()==null?"":uri.getRawQuery()).split("&")) {
            if(param.startsWith("contentId=")) try{return Integer.valueOf(URLDecoder.decode(param.substring(10),StandardCharsets.UTF_8));}catch(Exception e){return null;}
        }
        return null;
    }
}
