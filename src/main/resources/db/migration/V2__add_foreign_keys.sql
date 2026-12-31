-- 테이블 생성 순서와 무관하게 만들기 위해 외래 키를 마지막에 추가한다.

ALTER TABLE `ai`.`ai_chat_messages`
  ADD CONSTRAINT `ai_chat_messages_requester_user_id_fkey` FOREIGN KEY (requester_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `ai_chat_messages_session_id_fkey` FOREIGN KEY (session_id) REFERENCES `ai`.`ai_chat_sessions` (id) ON DELETE CASCADE;

ALTER TABLE `ai`.`ai_chat_sessions`
  ADD CONSTRAINT `ai_chat_sessions_trip_id_fkey` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `ai`.`ai_tool_calls`
  ADD CONSTRAINT `ai_tool_calls_request_message_id_fkey` FOREIGN KEY (request_message_id) REFERENCES `ai`.`ai_chat_messages` (id),
  ADD CONSTRAINT `ai_tool_calls_requested_by_user_id_fkey` FOREIGN KEY (requested_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `ai_tool_calls_result_message_id_fkey` FOREIGN KEY (result_message_id) REFERENCES `ai`.`ai_chat_messages` (id),
  ADD CONSTRAINT `ai_tool_calls_session_id_fkey` FOREIGN KEY (session_id) REFERENCES `ai`.`ai_chat_sessions` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `ai_tool_calls_trip_id_fkey` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `auth`.`user_auth_identities`
  ADD CONSTRAINT `user_oauth_identities_provider_id_fkey` FOREIGN KEY (provider_id) REFERENCES `auth`.`auth_providers` (id),
  ADD CONSTRAINT `user_oauth_identities_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_email_addresses`
  ADD CONSTRAINT `user_email_addresses_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_email_verification_tokens`
  ADD CONSTRAINT `email_verification_tokens_email_address_id_fkey` FOREIGN KEY (user_email_address_id) REFERENCES `auth`.`user_email_addresses` (id);

ALTER TABLE `auth`.`user_footprints`
  ADD CONSTRAINT `user_footprints_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id) ON DELETE CASCADE;

ALTER TABLE `auth`.`user_password_credentials`
  ADD CONSTRAINT `user_password_credentials_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_password_reset_tokens`
  ADD CONSTRAINT `password_reset_tokens_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_policy_acceptances`
  ADD CONSTRAINT `user_policy_acceptances_policy_document_id_fkey` FOREIGN KEY (policy_document_id) REFERENCES `auth`.`policy_documents` (id),
  ADD CONSTRAINT `user_policy_acceptances_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_profiles`
  ADD CONSTRAINT `user_profiles_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_roles`
  ADD CONSTRAINT `user_roles_granted_by_user_id_fkey` FOREIGN KEY (granted_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `user_roles_revoked_by_user_id_fkey` FOREIGN KEY (revoked_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `user_roles_role_id_fkey` FOREIGN KEY (role_id) REFERENCES `auth`.`roles` (id),
  ADD CONSTRAINT `user_roles_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id) ON DELETE CASCADE;

ALTER TABLE `auth`.`user_security_events`
  ADD CONSTRAINT `user_security_events_provider_id_fkey` FOREIGN KEY (provider_id) REFERENCES `auth`.`auth_providers` (id),
  ADD CONSTRAINT `user_security_events_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_sessions`
  ADD CONSTRAINT `user_sessions_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `auth`.`user_settings`
  ADD CONSTRAINT `user_settings_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `chat`.`trip_chat_messages`
  ADD CONSTRAINT `trip_chat_messages_deleted_by_user_id_fkey` FOREIGN KEY (deleted_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `trip_chat_messages_sender_user_id_fkey` FOREIGN KEY (sender_user_id) REFERENCES `auth`.`users` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `trip_chat_messages_trip_id_fkey` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `collab`.`collaboration_command_events`
  ADD CONSTRAINT `collaboration_command_events_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`content_reports`
  ADD CONSTRAINT `content_reports_reason_code_fkey` FOREIGN KEY (reason_code) REFERENCES `community`.`report_reasons` (code),
  ADD CONSTRAINT `content_reports_reporter_user_id_fkey` FOREIGN KEY (reporter_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `content_reports_resolved_by_fkey` FOREIGN KEY (resolved_by) REFERENCES `auth`.`users` (id);

ALTER TABLE `community`.`moderation_actions`
  ADD CONSTRAINT `moderation_actions_moderator_user_id_fkey` FOREIGN KEY (moderator_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `moderation_actions_report_id_fkey` FOREIGN KEY (report_id) REFERENCES `community`.`content_reports` (id) ON DELETE SET NULL;

ALTER TABLE `community`.`post_comments`
  ADD CONSTRAINT `post_comments_author_user_id_fkey` FOREIGN KEY (author_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `post_comments_parent_comment_id_fkey` FOREIGN KEY (parent_comment_id) REFERENCES `community`.`post_comments` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_comments_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`post_hashtags`
  ADD CONSTRAINT `post_hashtags_hashtag_id_fkey` FOREIGN KEY (hashtag_id) REFERENCES `community`.`hashtags` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_hashtags_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`post_likes`
  ADD CONSTRAINT `post_likes_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_likes_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `community`.`post_media`
  ADD CONSTRAINT `post_media_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`post_retrips`
  ADD CONSTRAINT `post_retrips_new_trip_id_fkey` FOREIGN KEY (new_trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_retrips_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_retrips_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`post_snapshot_days`
  ADD CONSTRAINT `post_snapshot_days_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`post_snapshot_items`
  ADD CONSTRAINT `post_snapshot_items_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_snapshot_items_snapshot_day_id_fkey` FOREIGN KEY (snapshot_day_id) REFERENCES `community`.`post_snapshot_days` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`post_snapshot_routes`
  ADD CONSTRAINT `post_snapshot_routes_destination_snapshot_item_id_fkey` FOREIGN KEY (destination_snapshot_item_id) REFERENCES `community`.`post_snapshot_items` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_snapshot_routes_origin_snapshot_item_id_fkey` FOREIGN KEY (origin_snapshot_item_id) REFERENCES `community`.`post_snapshot_items` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `post_snapshot_routes_post_id_fkey` FOREIGN KEY (post_id) REFERENCES `community`.`posts` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`posts`
  ADD CONSTRAINT `posts_published_by_user_id_fkey` FOREIGN KEY (published_by_user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `community`.`thread_likes`
  ADD CONSTRAINT `thread_likes_thread_id_fkey` FOREIGN KEY (thread_id) REFERENCES `community`.`threads` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `thread_likes_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `community`.`thread_media`
  ADD CONSTRAINT `thread_media_thread_id_fkey` FOREIGN KEY (thread_id) REFERENCES `community`.`threads` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`thread_replies`
  ADD CONSTRAINT `thread_replies_author_user_id_fkey` FOREIGN KEY (author_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `thread_replies_deleted_by_user_id_fkey` FOREIGN KEY (deleted_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `thread_replies_moderated_by_user_id_fkey` FOREIGN KEY (moderated_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `thread_replies_parent_reply_id_fkey` FOREIGN KEY (parent_reply_id) REFERENCES `community`.`thread_replies` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `thread_replies_thread_id_fkey` FOREIGN KEY (thread_id) REFERENCES `community`.`threads` (id) ON DELETE CASCADE;

ALTER TABLE `community`.`threads`
  ADD CONSTRAINT `threads_author_user_id_fkey` FOREIGN KEY (author_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `threads_deleted_by_user_id_fkey` FOREIGN KEY (deleted_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `threads_moderated_by_user_id_fkey` FOREIGN KEY (moderated_by_user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `geo`.`legal_regions`
  ADD CONSTRAINT `legal_regions_parent_code_fk` FOREIGN KEY (parent_code) REFERENCES `geo`.`legal_regions` (code);

ALTER TABLE `itinerary`.`itinerary_days`
  ADD CONSTRAINT `itinerary_days_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `itinerary`.`itinerary_items`
  ADD CONSTRAINT `itinerary_items_day_id_fk` FOREIGN KEY (itinerary_day_id) REFERENCES `itinerary`.`itinerary_days` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `itinerary_items_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `itinerary`.`map_drawings`
  ADD CONSTRAINT `map_drawings_day_id_fk` FOREIGN KEY (itinerary_day_id) REFERENCES `itinerary`.`itinerary_days` (id) ON DELETE SET NULL,
  ADD CONSTRAINT `map_drawings_media_file_id_fk` FOREIGN KEY (media_file_id) REFERENCES `media`.`media_files` (id) ON DELETE RESTRICT,
  ADD CONSTRAINT `map_drawings_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `itinerary`.`route_match_requests`
  ADD CONSTRAINT `route_match_requests_destination_item_id_fk` FOREIGN KEY (destination_itinerary_item_id) REFERENCES `itinerary`.`itinerary_items` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `route_match_requests_origin_item_id_fk` FOREIGN KEY (origin_itinerary_item_id) REFERENCES `itinerary`.`itinerary_items` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `route_match_requests_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `route_match_requests_trip_route_id_fk` FOREIGN KEY (trip_route_id) REFERENCES `itinerary`.`trip_routes` (id) ON DELETE SET NULL;

ALTER TABLE `itinerary`.`trip_routes`
  ADD CONSTRAINT `trip_routes_destination_item_id_fk` FOREIGN KEY (destination_itinerary_item_id) REFERENCES `itinerary`.`itinerary_items` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `trip_routes_origin_item_id_fk` FOREIGN KEY (origin_itinerary_item_id) REFERENCES `itinerary`.`itinerary_items` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `trip_routes_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `media`.`upload_intents`
  ADD CONSTRAINT `media_upload_intents_media_file_fk` FOREIGN KEY (media_file_id) REFERENCES `media`.`media_files` (id) ON DELETE SET NULL;

ALTER TABLE `notification`.`notifications`
  ADD CONSTRAINT `notifications_actor_user_id_fkey` FOREIGN KEY (actor_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `notifications_recipient_user_id_fkey` FOREIGN KEY (recipient_user_id) REFERENCES `auth`.`users` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `notifications_trip_id_fkey` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `planning`.`checklist_item_member_statuses`
  ADD CONSTRAINT `checklist_item_member_statuses_checklist_item_id_fkey` FOREIGN KEY (checklist_item_id) REFERENCES `planning`.`checklist_items` (id) ON DELETE CASCADE;

ALTER TABLE `planning`.`checklist_items`
  ADD CONSTRAINT `checklist_items_checklist_id_fkey` FOREIGN KEY (checklist_id) REFERENCES `planning`.`checklists` (id) ON DELETE CASCADE;

ALTER TABLE `preference`.`onboarding_survey_places`
  ADD CONSTRAINT `fk_onboarding_survey_place_version` FOREIGN KEY (survey_version_id) REFERENCES `preference`.`onboarding_survey_versions` (id);

ALTER TABLE `preference`.`place_tag_enrichment_candidates`
  ADD CONSTRAINT `fk_place_tag_enrichment_candidates_enrichment` FOREIGN KEY (enrichment_id) REFERENCES `preference`.`place_tag_enrichments` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_place_tag_enrichment_candidates_tag` FOREIGN KEY (matched_tag_id) REFERENCES `preference`.`preference_tags` (id);

ALTER TABLE `preference`.`place_tag_enrichment_tags`
  ADD CONSTRAINT `fk_place_tag_enrichment_tags_enrichment` FOREIGN KEY (enrichment_id) REFERENCES `preference`.`place_tag_enrichments` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_place_tag_enrichment_tags_statistic_run` FOREIGN KEY (tag_statistic_run_id) REFERENCES `preference`.`tag_statistic_runs` (id),
  ADD CONSTRAINT `fk_place_tag_enrichment_tags_tag` FOREIGN KEY (tag_id) REFERENCES `preference`.`preference_tags` (id);

ALTER TABLE `preference`.`place_tag_enrichments`
  ADD CONSTRAINT `fk_place_tag_enrichments_statistic_run` FOREIGN KEY (tag_statistic_run_id) REFERENCES `preference`.`tag_statistic_runs` (id);

ALTER TABLE `preference`.`preference_tags`
  ADD CONSTRAINT `fk_preference_tags_parent` FOREIGN KEY (parent_tag_id) REFERENCES `preference`.`preference_tags` (id);

ALTER TABLE `preference`.`synthetic_persona_tag_preferences`
  ADD CONSTRAINT `fk_synthetic_persona_tag_preferences_persona` FOREIGN KEY (persona_id) REFERENCES `preference`.`synthetic_personas` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_synthetic_persona_tag_preferences_tag` FOREIGN KEY (tag_id) REFERENCES `preference`.`preference_tags` (id);

ALTER TABLE `preference`.`synthetic_swipe_events`
  ADD CONSTRAINT `fk_synthetic_swipe_events_enrichment` FOREIGN KEY (place_tag_enrichment_id) REFERENCES `preference`.`place_tag_enrichments` (id),
  ADD CONSTRAINT `fk_synthetic_swipe_events_persona` FOREIGN KEY (persona_id) REFERENCES `preference`.`synthetic_personas` (id) ON DELETE CASCADE;

ALTER TABLE `preference`.`tag_statistics`
  ADD CONSTRAINT `fk_tag_statistics_run` FOREIGN KEY (run_id) REFERENCES `preference`.`tag_statistic_runs` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_tag_statistics_tag` FOREIGN KEY (tag_id) REFERENCES `preference`.`preference_tags` (id);

ALTER TABLE `preference`.`user_onboarding_responses`
  ADD CONSTRAINT `fk_user_onboarding_response_place` FOREIGN KEY (survey_version_id, provider, external_place_id) REFERENCES `preference`.`onboarding_survey_places` (survey_version_id, provider, external_place_id),
  ADD CONSTRAINT `fk_user_onboarding_response_user` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `preference`.`user_place_reactions`
  ADD CONSTRAINT `fk_user_place_reactions_enrichment` FOREIGN KEY (place_tag_enrichment_id) REFERENCES `preference`.`place_tag_enrichments` (id);

ALTER TABLE `preference`.`user_place_vote_evidences`
  ADD CONSTRAINT `user_place_vote_evidences_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id);

ALTER TABLE `preference`.`user_preference_tag_weights`
  ADD CONSTRAINT `fk_user_preference_tag_weights_tag` FOREIGN KEY (tag_id) REFERENCES `preference`.`preference_tags` (id);

ALTER TABLE `preference`.`user_swipe_events`
  ADD CONSTRAINT `fk_user_swipe_events_enrichment` FOREIGN KEY (place_tag_enrichment_id) REFERENCES `preference`.`place_tag_enrichments` (id);

ALTER TABLE `social`.`user_follows`
  ADD CONSTRAINT `user_follows_follower_user_id_fkey` FOREIGN KEY (follower_user_id) REFERENCES `auth`.`users` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `user_follows_following_user_id_fkey` FOREIGN KEY (following_user_id) REFERENCES `auth`.`users` (id) ON DELETE CASCADE;

ALTER TABLE `tourism_source`.`attraction_images`
  ADD CONSTRAINT `fk_attraction_images_attraction` FOREIGN KEY (attraction_no) REFERENCES `tourism_source`.`attractions` (no) ON DELETE CASCADE;

ALTER TABLE `tourism_source`.`attractions`
  ADD CONSTRAINT `fk_attractions_content_type` FOREIGN KEY (content_type_id) REFERENCES `tourism_source`.`contenttypes` (content_type_id);

ALTER TABLE `tourism_source`.`contest_award_photo_matches`
  ADD CONSTRAINT `fk_contest_award_photo_matches_attraction` FOREIGN KEY (attraction_no) REFERENCES `tourism_source`.`attractions` (no) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_contest_award_photo_matches_photo` FOREIGN KEY (photo_id) REFERENCES `tourism_source`.`contest_award_photos` (id) ON DELETE CASCADE;

ALTER TABLE `tourism_source`.`contest_award_photos`
  ADD CONSTRAINT `fk_contest_award_photos_contest` FOREIGN KEY (contest_id) REFERENCES `tourism_source`.`photo_contests` (id) ON DELETE SET NULL;

ALTER TABLE `tourism_source`.`guguns`
  ADD CONSTRAINT `fk_guguns_sido` FOREIGN KEY (sido_code) REFERENCES `tourism_source`.`sidos` (sido_code) ON DELETE CASCADE;

ALTER TABLE `tourism_source`.`region_aliases`
  ADD CONSTRAINT `fk_region_aliases_gugun` FOREIGN KEY (sido_code, gugun_code) REFERENCES `tourism_source`.`guguns` (sido_code, gugun_code) ON DELETE CASCADE,
  ADD CONSTRAINT `fk_region_aliases_sido` FOREIGN KEY (sido_code) REFERENCES `tourism_source`.`sidos` (sido_code) ON DELETE CASCADE;

ALTER TABLE `trip`.`trip_invites`
  ADD CONSTRAINT `trip_invites_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `trip`.`trip_members`
  ADD CONSTRAINT `trip_members_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `trip`.`trip_regions`
  ADD CONSTRAINT `trip_regions_trip_id_fk` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `voting`.`vote_session_candidates`
  ADD CONSTRAINT `vote_session_candidates_vote_session_id_fkey` FOREIGN KEY (vote_session_id) REFERENCES `voting`.`vote_sessions` (id) ON DELETE CASCADE;

ALTER TABLE `voting`.`vote_session_itinerary_links`
  ADD CONSTRAINT `vote_session_itinerary_links_candidate_id_fkey` FOREIGN KEY (candidate_id) REFERENCES `voting`.`vote_session_candidates` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `vote_session_itinerary_links_vote_session_id_fkey` FOREIGN KEY (vote_session_id) REFERENCES `voting`.`vote_sessions` (id) ON DELETE CASCADE;

ALTER TABLE `voting`.`vote_session_participants`
  ADD CONSTRAINT `vote_session_participants_user_id_fkey` FOREIGN KEY (user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `vote_session_participants_vote_session_id_fkey` FOREIGN KEY (vote_session_id) REFERENCES `voting`.`vote_sessions` (id) ON DELETE CASCADE;

ALTER TABLE `voting`.`vote_session_regions`
  ADD CONSTRAINT `vote_session_regions_vote_session_id_fkey` FOREIGN KEY (vote_session_id) REFERENCES `voting`.`vote_sessions` (id) ON DELETE CASCADE;

ALTER TABLE `voting`.`vote_sessions`
  ADD CONSTRAINT `vote_sessions_completed_by_user_id_fkey` FOREIGN KEY (completed_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `vote_sessions_created_by_user_id_fkey` FOREIGN KEY (created_by_user_id) REFERENCES `auth`.`users` (id),
  ADD CONSTRAINT `vote_sessions_trip_id_fkey` FOREIGN KEY (trip_id) REFERENCES `trip`.`trips` (id) ON DELETE CASCADE;

ALTER TABLE `voting`.`vote_stickers`
  ADD CONSTRAINT `vote_stickers_candidate_id_fkey` FOREIGN KEY (candidate_id) REFERENCES `voting`.`vote_session_candidates` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `vote_stickers_participant_id_fkey` FOREIGN KEY (participant_id) REFERENCES `voting`.`vote_session_participants` (id) ON DELETE CASCADE,
  ADD CONSTRAINT `vote_stickers_vote_session_id_fkey` FOREIGN KEY (vote_session_id) REFERENCES `voting`.`vote_sessions` (id) ON DELETE CASCADE;
