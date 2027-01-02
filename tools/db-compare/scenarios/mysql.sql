-- @place_search_keyword
SELECT a.content_id, a.title FROM tourism_source.attractions a LEFT JOIN tourism_source.contenttypes ct ON ct.content_type_id = a.content_type_id WHERE (lower(a.title) LIKE '%해수욕장%' OR lower(coalesce(a.addr1,'')) LIKE '%해수욕장%' OR lower(coalesce(a.addr2,'')) LIKE '%해수욕장%') ORDER BY a.source_modified_at DESC, a.imported_at DESC, a.no DESC LIMIT 20
-- @place_search_count
SELECT count(*) FROM tourism_source.attractions a LEFT JOIN tourism_source.contenttypes ct ON ct.content_type_id = a.content_type_id WHERE (lower(a.title) LIKE '%해수욕장%' OR lower(coalesce(a.addr1,'')) LIKE '%해수욕장%' OR lower(coalesce(a.addr2,'')) LIKE '%해수욕장%')
-- @place_region_cast
SELECT a.content_id, a.title FROM tourism_source.attractions a WHERE CAST(a.area_code AS CHAR) = '39' AND CAST(a.si_gun_gu_code AS CHAR) = '4' ORDER BY (nullif(a.first_image1,'') IS NOT NULL OR nullif(a.first_image2,'') IS NOT NULL) DESC, md5(concat(a.content_id, 'seed')) LIMIT 20
-- @place_bbox_seoul
SELECT a.content_id, a.title FROM tourism_source.attractions a WHERE a.longitude BETWEEN 126.9 AND 127.1 AND a.latitude BETWEEN 37.45 AND 37.6 ORDER BY a.source_modified_at DESC, a.imported_at DESC, a.no DESC LIMIT 100
-- @chat_first_page
SELECT m.id, m.content, p.display_name FROM chat.trip_chat_messages m JOIN auth.user_profiles p ON p.user_id = m.sender_user_id WHERE m.trip_id = UUID_TO_BIN('00000000-0000-4000-8000-000000000001') ORDER BY m.created_at DESC, m.id DESC LIMIT 50 OFFSET 0
-- @chat_deep_offset_50000
SELECT m.id, m.content, p.display_name FROM chat.trip_chat_messages m JOIN auth.user_profiles p ON p.user_id = m.sender_user_id WHERE m.trip_id = UUID_TO_BIN('00000000-0000-4000-8000-000000000001') ORDER BY m.created_at DESC, m.id DESC LIMIT 50 OFFSET 50000
