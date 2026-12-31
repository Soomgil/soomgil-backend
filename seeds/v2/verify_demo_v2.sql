-- 데모 데이터 v2 품질 검사(MySQL). 하나라도 어긋나면 실패해 배포 전에 드러나게 한다.
DROP PROCEDURE IF EXISTS verify_demo_v2;
DELIMITER //
CREATE PROCEDURE verify_demo_v2()
BEGIN
  DECLARE v_users, v_demo_onboarded, v_trips, v_demo_trips, v_empty_trips, v_posts INT;
  DECLARE v_posts_without_media, v_posts_without_cover, v_non_kto_items, v_demo1_reactions, v_demo2_reactions, v_votes_completed INT;
  DECLARE v_chat_trips, v_checklist_trips, v_note_trips, v_routes, v_comments, v_likes INT;
  DECLARE v_follows, v_stale_urls, v_missing_avatars INT;
  DECLARE v_regions, v_message TEXT;

  SELECT count(*) INTO v_users FROM auth.users WHERE status = 'ACTIVE';
  SELECT count(*) INTO v_demo_onboarded FROM auth.users u JOIN auth.user_email_addresses e ON e.user_id = u.id
    WHERE e.normalized_email IN ('demo1@soomgil.app','demo2@soomgil.app') AND u.onboarding_completed_at IS NOT NULL;
  SELECT count(*) INTO v_trips FROM trip.trips WHERE status = 'ACTIVE' AND deleted_at IS NULL;
  SELECT count(DISTINCT t.id) INTO v_demo_trips FROM trip.trips t JOIN trip.trip_members m ON m.trip_id = t.id AND m.status = 'ACTIVE'
    JOIN auth.user_email_addresses e ON e.user_id = m.user_id WHERE e.normalized_email IN ('demo1@soomgil.app','demo2@soomgil.app') AND t.deleted_at IS NULL;
  SELECT count(*) INTO v_empty_trips FROM trip.trips t WHERE t.deleted_at IS NULL
    AND NOT EXISTS (SELECT 1 FROM itinerary.itinerary_items i WHERE i.trip_id = t.id AND i.deleted_at IS NULL);
  SELECT count(*) INTO v_posts FROM community.posts WHERE deleted_at IS NULL AND visibility = 'PUBLIC';
  SELECT count(*) INTO v_posts_without_media FROM community.posts p WHERE p.deleted_at IS NULL
    AND NOT EXISTS (SELECT 1 FROM community.post_media pm WHERE pm.post_id = p.id);
  SELECT count(*) INTO v_posts_without_cover FROM community.posts WHERE deleted_at IS NULL AND cover_media_file_id IS NULL;
  SELECT count(*) INTO v_non_kto_items FROM itinerary.itinerary_items i WHERE i.deleted_at IS NULL AND i.item_type = 'PLACE'
    AND NOT EXISTS (SELECT 1 FROM tourism_source.attractions a WHERE CAST(a.content_id AS CHAR) = i.external_place_id);
  SELECT count(*) INTO v_demo1_reactions FROM preference.user_place_reactions r JOIN auth.user_email_addresses e ON e.user_id = r.user_id WHERE e.normalized_email = 'demo1@soomgil.app';
  SELECT count(*) INTO v_demo2_reactions FROM preference.user_place_reactions r JOIN auth.user_email_addresses e ON e.user_id = r.user_id WHERE e.normalized_email = 'demo2@soomgil.app';
  SELECT count(*) INTO v_votes_completed FROM voting.vote_sessions WHERE status = 'COMPLETED';
  SELECT count(DISTINCT trip_id) INTO v_chat_trips FROM chat.trip_chat_messages;
  SELECT count(DISTINCT trip_id) INTO v_checklist_trips FROM planning.checklists WHERE deleted_at IS NULL;
  SELECT count(DISTINCT trip_id) INTO v_note_trips FROM planning.trip_notes WHERE deleted_at IS NULL;
  SELECT count(*) INTO v_routes FROM itinerary.trip_routes WHERE deleted_at IS NULL;
  SELECT count(*) INTO v_comments FROM community.post_comments WHERE deleted_at IS NULL;
  SELECT count(*) INTO v_likes FROM community.post_likes;
  SELECT count(*) INTO v_follows FROM social.user_follows WHERE deleted_at IS NULL;
  SELECT count(*) INTO v_stale_urls FROM (
    SELECT public_url AS u FROM media.media_files UNION ALL SELECT profile_image_url FROM auth.user_profiles UNION ALL SELECT thumbnail_url FROM itinerary.itinerary_items
  ) x WHERE u LIKE '%cdn.soomgil.test%' OR u LIKE '%pravatar%' OR u LIKE '%unsplash%' OR u LIKE '%picsum%';
  SELECT count(*) INTO v_missing_avatars FROM auth.user_profiles WHERE profile_image_url IS NULL;
  SELECT GROUP_CONCAT(DISTINCT LEFT(r.legal_region_code, 2) ORDER BY LEFT(r.legal_region_code, 2) SEPARATOR ',') INTO v_regions FROM trip.trip_regions r;

  SELECT v_users AS users, v_demo_onboarded AS demo_onboarded, v_trips AS trips, v_demo_trips AS demo_trips, v_empty_trips AS empty_trips,
    v_posts AS posts, v_posts_without_media AS no_media, v_posts_without_cover AS no_cover, v_non_kto_items AS non_kto_items, v_demo1_reactions AS demo1_reactions,
    v_demo2_reactions AS demo2_reactions, v_votes_completed AS votes_completed, v_chat_trips AS chat_trips, v_checklist_trips AS checklist_trips, v_note_trips AS note_trips,
    v_routes AS routes, v_comments AS comments, v_likes AS likes, v_follows AS follows, v_stale_urls AS stale_urls,
    v_missing_avatars AS missing_avatars, v_regions AS regions;

  SET v_message = CASE
    WHEN v_users < 14
      THEN CONCAT('expected 14 active users, got ', v_users)
    WHEN v_demo_onboarded <> 2
      THEN CONCAT('demo accounts must have completed onboarding (got ', v_demo_onboarded, ')')
    WHEN v_demo_trips < 6
      THEN CONCAT('demo accounts must be members of the 6 main trips (got ', v_demo_trips, ')')
    WHEN v_empty_trips > 0
      THEN CONCAT(v_empty_trips, ' trips have no itinerary items')
    WHEN v_posts < 18
      THEN CONCAT('expected >= 18 public posts, got ', v_posts)
    WHEN v_posts_without_media > 0 OR v_posts_without_cover > 0
      THEN CONCAT('every post needs real photos (no_media=', v_posts_without_media, ' no_cover=', v_posts_without_cover, ')')
    WHEN v_non_kto_items > 0
      THEN CONCAT(v_non_kto_items, ' itinerary items reference unknown KTO places')
    WHEN v_demo1_reactions < 20 OR v_demo2_reactions < 20
      THEN CONCAT('demo accounts need >= 20 swipes (demo1=', v_demo1_reactions, ' demo2=', v_demo2_reactions, ')')
    WHEN v_votes_completed < 1
      THEN 'expected a completed vote session'
    WHEN v_chat_trips < 6 OR v_checklist_trips < 6 OR v_note_trips < 6
      THEN CONCAT('main trips need chat/checklists/notes (chat=', v_chat_trips, ' checklists=', v_checklist_trips, ' notes=', v_note_trips, ')')
    WHEN v_comments < 30 OR v_likes < 60 OR v_follows < 20
      THEN CONCAT('community engagement too thin (comments=', v_comments, ' likes=', v_likes, ' follows=', v_follows, ')')
    WHEN v_stale_urls > 0
      THEN CONCAT(v_stale_urls, ' legacy/stock image URLs remain')
    WHEN v_missing_avatars > 0
      THEN CONCAT(v_missing_avatars, ' users have no profile image')
    WHEN v_regions IS NULL OR LENGTH(v_regions) - LENGTH(REPLACE(v_regions, ',', '')) < 5
      THEN CONCAT('trips must span 6 regions (got ', COALESCE(v_regions, 'NULL'), ')')
  END;
  IF v_message IS NOT NULL THEN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
  END IF;
  SELECT 'demo v2 dataset OK' AS result;
END //
DELIMITER ;
CALL verify_demo_v2();
DROP PROCEDURE verify_demo_v2;
