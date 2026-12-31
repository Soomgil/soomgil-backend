-- PostgreSQL V1~V62를 적용한 최종 스키마를 MySQL 8.4로 옮긴 기준 스키마.
-- uuid는 BINARY(16), timestamptz는 UTC로 저장하는 DATETIME(6), jsonb는 JSON으로 바꿨다.
-- utf8mb4_0900_bin은 기존 DB처럼 대소문자를 구분하고 코드 포인트 순서로 정렬한다.

CREATE DATABASE IF NOT EXISTS `ai` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `ai`.`ai_chat_messages` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `session_id` BINARY(16) NOT NULL,
  `requester_user_id` BINARY(16) NULL,
  `role` VARCHAR(30) NOT NULL,
  `content` MEDIUMTEXT NOT NULL,
  `tool_call_id` BINARY(16) NULL,
  `metadata` JSON NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_ai_chat_messages_created_at` (`created_at`),
  KEY `idx_ai_chat_messages_requester_user_id` (`requester_user_id`),
  KEY `idx_ai_chat_messages_role` (`role`),
  KEY `idx_ai_chat_messages_session_created_id` (`session_id`, `created_at`, `id`),
  KEY `idx_ai_chat_messages_session_id` (`session_id`),
  KEY `idx_ai_chat_messages_tool_call_id` (`tool_call_id`)
) ENGINE = InnoDB;

CREATE TABLE `ai`.`ai_chat_sessions` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `trip_id` BINARY(16) NOT NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  `summary` MEDIUMTEXT NULL,
  `summary_updated_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `expires_at` DATETIME(6) NULL,
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ai_chat_sessions_status` (`status`),
  UNIQUE KEY `uq_ai_chat_sessions_trip_id` (`trip_id`)
) ENGINE = InnoDB;

CREATE TABLE `ai`.`ai_tool_calls` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `session_id` BINARY(16) NOT NULL,
  `trip_id` BINARY(16) NOT NULL,
  `request_message_id` BINARY(16) NULL,
  `result_message_id` BINARY(16) NULL,
  `requested_by_user_id` BINARY(16) NOT NULL,
  `websocket_session_id` VARCHAR(120) NULL,
  `tool_name` VARCHAR(120) NOT NULL,
  `execution_policy` VARCHAR(40) NOT NULL,
  `arguments` JSON NOT NULL,
  `result` JSON NULL,
  `status` VARCHAR(40) NOT NULL DEFAULT 'REQUESTED',
  `version_before` BIGINT NULL,
  `version_after` BIGINT NULL,
  `undo_redo_available` BOOLEAN NOT NULL DEFAULT false,
  `undo_command` JSON NULL,
  `redo_command` JSON NULL,
  `error_code` VARCHAR(120) NULL,
  `error_message` MEDIUMTEXT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `completed_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_ai_tool_calls_created_at` (`created_at`),
  KEY `idx_ai_tool_calls_requested_by_user_id` (`requested_by_user_id`),
  KEY `idx_ai_tool_calls_session_id` (`session_id`),
  KEY `idx_ai_tool_calls_status` (`status`),
  KEY `idx_ai_tool_calls_tool_name` (`tool_name`),
  KEY `idx_ai_tool_calls_trip_id` (`trip_id`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `auth` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `auth`.`auth_providers` (
  `id` SMALLINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(40) NOT NULL,
  `display_name` VARCHAR(80) NOT NULL,
  `auth_type` VARCHAR(30) NOT NULL DEFAULT 'OAUTH2',
  `issuer` TEXT NULL,
  `is_active` BOOLEAN NOT NULL DEFAULT true,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `auth_providers_code_key` (`code`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`policy_documents` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `policy_code` VARCHAR(80) NOT NULL,
  `version` VARCHAR(40) NOT NULL,
  `language_code` VARCHAR(12) NOT NULL DEFAULT 'ko',
  `title` VARCHAR(160) NOT NULL,
  `content_url` TEXT NULL,
  `content_hash` VARCHAR(128) NULL,
  `is_required` BOOLEAN NOT NULL DEFAULT true,
  `published_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `retired_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_auth_policy_documents_is_required` (`is_required`),
  KEY `idx_auth_policy_documents_language_code` (`language_code`),
  UNIQUE KEY `uq_auth_policy_documents_code_version_language` ((CASE WHEN (retired_at IS NULL) THEN policy_code END), `version`, `language_code`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`roles` (
  `id` SMALLINT NOT NULL AUTO_INCREMENT,
  `code` VARCHAR(40) NOT NULL,
  `display_name` VARCHAR(80) NOT NULL,
  `description` TEXT NULL,
  `is_system` BOOLEAN NOT NULL DEFAULT true,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `roles_code_key` (`code`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_auth_identities` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `user_id` BINARY(16) NOT NULL,
  `provider_id` SMALLINT NOT NULL,
  `provider_subject` VARCHAR(320) NOT NULL,
  `provider_email` VARCHAR(320) NULL,
  `provider_display_name` VARCHAR(120) NULL,
  `linked_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `last_login_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `provider_email_verified` BOOLEAN NOT NULL DEFAULT false,
  `provider_profile` JSON NULL,
  PRIMARY KEY (`id`),
  KEY `idx_auth_user_auth_identities_provider_email` (`provider_id`, `provider_email`),
  KEY `idx_auth_user_auth_identities_user_id` (`user_id`),
  UNIQUE KEY `uq_auth_user_auth_identities_provider_subject` (`provider_id`, `provider_subject`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_email_addresses` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `user_id` BINARY(16) NOT NULL,
  `email` VARCHAR(320) NOT NULL,
  `normalized_email` VARCHAR(320) NOT NULL,
  `is_primary` BOOLEAN NOT NULL DEFAULT false,
  `verified_at` DATETIME(6) NULL,
  `verification_last_sent_at` DATETIME(6) NULL,
  `removed_at` DATETIME(6) NULL,
  `removed_reason` VARCHAR(120) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_auth_user_email_addresses_normalized_email` (`normalized_email`),
  KEY `idx_auth_user_email_addresses_removed_at` (`removed_at`),
  KEY `idx_auth_user_email_addresses_user_id` (`user_id`),
  KEY `idx_auth_user_email_addresses_verified_at` (`verified_at`),
  UNIQUE KEY `uq_auth_user_email_addresses_active_normalized_email` ((CASE WHEN (removed_at IS NULL) THEN normalized_email END)),
  UNIQUE KEY `uq_auth_user_email_addresses_one_active_primary` ((CASE WHEN ((is_primary = true) AND (removed_at IS NULL)) THEN user_id END))
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_email_verification_tokens` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `user_email_address_id` BINARY(16) NOT NULL,
  `token_hash` VARCHAR(255) NOT NULL,
  `expires_at` DATETIME(6) NOT NULL,
  `used_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `requested_by_ip_hash` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `email_verification_tokens_token_hash_key` (`token_hash`),
  KEY `idx_auth_user_email_verification_tokens_expires_at` (`expires_at`),
  KEY `idx_auth_user_email_verification_tokens_user_email_address_id` (`user_email_address_id`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_footprints` (
  `user_id` BINARY(16) NOT NULL,
  `region` VARCHAR(24) NOT NULL,
  `recorded_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`user_id`, `region`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_password_credentials` (
  `user_id` BINARY(16) NOT NULL,
  `password_hash` VARCHAR(255) NOT NULL,
  `password_algorithm` VARCHAR(40) NOT NULL DEFAULT 'bcrypt',
  `password_hash_params` JSON NULL,
  `password_changed_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `failed_login_count` INT NOT NULL DEFAULT 0,
  `locked_until` DATETIME(6) NULL,
  `last_failed_login_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`user_id`),
  KEY `idx_auth_user_password_credentials_locked_until` (`locked_until`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_password_reset_tokens` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `user_id` BINARY(16) NOT NULL,
  `token_hash` VARCHAR(255) NOT NULL,
  `expires_at` DATETIME(6) NOT NULL,
  `used_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `requested_by_ip_hash` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `password_reset_tokens_token_hash_key` (`token_hash`),
  KEY `idx_auth_user_password_reset_tokens_expires_at` (`expires_at`),
  KEY `idx_auth_user_password_reset_tokens_user_id` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_policy_acceptances` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `user_id` BINARY(16) NOT NULL,
  `policy_document_id` BINARY(16) NOT NULL,
  `acceptance_method` VARCHAR(40) NOT NULL DEFAULT 'EXPLICIT',
  `accepted_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `ip_address_hash` VARCHAR(255) NULL,
  `user_agent_hash` VARCHAR(255) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_auth_user_policy_acceptances_policy_document_id` (`policy_document_id`),
  KEY `idx_auth_user_policy_acceptances_user_id` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_profiles` (
  `user_id` BINARY(16) NOT NULL,
  `display_name` VARCHAR(80) NOT NULL,
  `profile_image_url` TEXT NULL,
  `profile_media_file_id` BINARY(16) NULL,
  `bio` VARCHAR(500) NULL,
  `profile_visibility` VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `travel_type` VARCHAR(4) NULL,
  PRIMARY KEY (`user_id`),
  CONSTRAINT `user_profiles_travel_type_check` CHECK (((travel_type) IN ('REST', 'SNAP', 'TREK', 'BITE'))),
  KEY `idx_auth_user_profiles_display_name` (`display_name`),
  KEY `idx_auth_user_profiles_profile_visibility` (`profile_visibility`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_roles` (
  `user_id` BINARY(16) NOT NULL,
  `role_id` SMALLINT NOT NULL,
  `granted_by_user_id` BINARY(16) NULL,
  `granted_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `revoked_at` DATETIME(6) NULL,
  `revoked_by_user_id` BINARY(16) NULL,
  `revocation_reason` VARCHAR(120) NULL,
  PRIMARY KEY (`user_id`, `role_id`),
  KEY `idx_auth_user_roles_granted_by_user_id` (`granted_by_user_id`),
  KEY `idx_auth_user_roles_revoked_at` (`revoked_at`),
  KEY `idx_auth_user_roles_revoked_by_user_id` (`revoked_by_user_id`),
  KEY `idx_auth_user_roles_role_id` (`role_id`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_security_events` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BINARY(16) NULL,
  `actor_user_id` BINARY(16) NULL,
  `provider_id` SMALLINT NULL,
  `normalized_identifier` VARCHAR(320) NULL,
  `event_type` VARCHAR(80) NOT NULL,
  `success` BOOLEAN NOT NULL DEFAULT false,
  `failure_reason` VARCHAR(120) NULL,
  `ip_address_hash` VARCHAR(255) NULL,
  `user_agent_hash` VARCHAR(255) NULL,
  `metadata` JSON NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_auth_user_security_events_created_at` (`created_at`),
  KEY `idx_auth_user_security_events_event_type` (`event_type`),
  KEY `idx_auth_user_security_events_user_id` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_sessions` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `user_id` BINARY(16) NOT NULL,
  `refresh_token_hash` VARCHAR(255) NOT NULL,
  `refresh_token_family_id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `refresh_token_version` INT NOT NULL DEFAULT 1,
  `device_name` VARCHAR(120) NULL,
  `device_os` VARCHAR(120) NULL,
  `ip_address_hash` VARCHAR(255) NULL,
  `user_agent_hash` VARCHAR(255) NULL,
  `last_used_at` DATETIME(6) NULL,
  `last_refreshed_at` DATETIME(6) NULL,
  `expires_at` DATETIME(6) NOT NULL,
  `revoked_at` DATETIME(6) NULL,
  `revoked_by_user_id` BINARY(16) NULL,
  `revocation_reason` VARCHAR(120) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `user_sessions_refresh_token_hash_key` (`refresh_token_hash`),
  KEY `idx_auth_user_sessions_expires_at` (`expires_at`),
  KEY `idx_auth_user_sessions_family_id` (`refresh_token_family_id`),
  KEY `idx_auth_user_sessions_revoked_at` (`revoked_at`),
  KEY `idx_auth_user_sessions_user_id` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`user_settings` (
  `user_id` BINARY(16) NOT NULL,
  `display_language` VARCHAR(12) NOT NULL DEFAULT 'ko',
  `timezone` VARCHAR(50) NOT NULL DEFAULT 'Asia/Seoul',
  `marketing_email_opt_in` BOOLEAN NOT NULL DEFAULT false,
  `marketing_email_opted_in_at` DATETIME(6) NULL,
  `marketing_email_opted_out_at` DATETIME(6) NULL,
  `trip_invite_email_opt_in` BOOLEAN NOT NULL DEFAULT true,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `auth`.`users` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `status` VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  `status_reason` VARCHAR(255) NULL,
  `status_changed_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `last_login_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `deletion_requested_at` DATETIME(6) NULL,
  `deletion_scheduled_at` DATETIME(6) NULL,
  `deleted_at` DATETIME(6) NULL,
  `onboarding_completed_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_auth_users_created_at` (`created_at`),
  KEY `idx_auth_users_deleted_at` (`deleted_at`),
  KEY `idx_auth_users_deletion_scheduled_at` (`deletion_scheduled_at`),
  KEY `idx_auth_users_status` (`status`),
  KEY `idx_auth_users_status_changed_at` (`status_changed_at`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `chat` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `chat`.`trip_chat_messages` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `trip_id` BINARY(16) NOT NULL,
  `sender_user_id` BINARY(16) NOT NULL,
  `content` MEDIUMTEXT NOT NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `deleted_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_chat_trip_chat_messages_created_at` (`created_at`),
  KEY `idx_chat_trip_chat_messages_deleted_at` (`deleted_at`),
  KEY `idx_chat_trip_chat_messages_sender_user_id` (`sender_user_id`),
  KEY `idx_chat_trip_chat_messages_trip_created_id` (`trip_id`, `created_at`, `id`),
  KEY `idx_chat_trip_chat_messages_trip_id` (`trip_id`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `collab` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `collab`.`collaboration_command_events` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `trip_id` BINARY(16) NOT NULL,
  `actor_user_id` BINARY(16) NOT NULL,
  `websocket_session_id` VARCHAR(120) NULL,
  `source` VARCHAR(30) NOT NULL,
  `command_type` VARCHAR(80) NOT NULL,
  `aggregate_type` VARCHAR(80) NOT NULL,
  `aggregate_id` BINARY(16) NULL,
  `version_before` BIGINT NULL,
  `version_after` BIGINT NULL,
  `payload` JSON NOT NULL,
  `inverse_payload` JSON NULL,
  `redo_payload` JSON NULL,
  `created_at` DATETIME(6) NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `collaboration_command_events_source_check` CHECK (((source) IN ('USER', 'AI_TOOL', 'UNDO', 'REDO'))),
  KEY `collaboration_command_events_actor_user_id_idx` (`actor_user_id`),
  KEY `collaboration_command_events_command_type_idx` (`command_type`),
  KEY `collaboration_command_events_created_at_idx` (`created_at`),
  KEY `collaboration_command_events_trip_id_idx` (`trip_id`),
  KEY `collaboration_command_events_websocket_session_id_idx` (`websocket_session_id`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `community` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `community`.`content_reports` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `reporter_user_id` BINARY(16) NOT NULL,
  `target_type` VARCHAR(20) NOT NULL,
  `target_id` BINARY(16) NOT NULL,
  `reason_code` VARCHAR(40) NOT NULL,
  `detail` TEXT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'OPEN',
  `resolution_note` TEXT NULL,
  `resolved_by` BINARY(16) NULL,
  `resolved_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_content_reports_status` (`status`, `created_at` DESC),
  KEY `idx_content_reports_target` (`target_type`, `target_id`),
  UNIQUE KEY `uq_content_reports_reporter_target` ((CASE WHEN ((status) IN ('OPEN', 'REVIEWING')) THEN reporter_user_id END), `target_type`, `target_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`hashtags` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `name` VARCHAR(60) NOT NULL,
  `normalized_name` VARCHAR(60) NOT NULL,
  `usage_count` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_community_hashtags_name` (`name`),
  KEY `idx_community_hashtags_usage_count` (`usage_count`),
  UNIQUE KEY `uq_community_hashtags_normalized_name` (`normalized_name`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`moderation_actions` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `moderator_user_id` BINARY(16) NOT NULL,
  `target_type` VARCHAR(20) NOT NULL,
  `target_id` BINARY(16) NOT NULL,
  `action` VARCHAR(20) NOT NULL,
  `moderation_status` VARCHAR(20) NULL,
  `moderation_reason` VARCHAR(255) NULL,
  `report_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_moderation_actions_moderator` (`moderator_user_id`),
  KEY `idx_moderation_actions_report` (`report_id`),
  KEY `idx_moderation_actions_target` (`target_type`, `target_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_comments` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `post_id` BINARY(16) NOT NULL,
  `parent_comment_id` BINARY(16) NULL,
  `author_user_id` BINARY(16) NOT NULL,
  `content` MEDIUMTEXT NOT NULL,
  `depth` INT NOT NULL DEFAULT 0,
  `moderation_status` VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
  `deleted_at` DATETIME(6) NULL,
  `deleted_reason` VARCHAR(120) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_community_post_comments_author_user_id` (`author_user_id`),
  KEY `idx_community_post_comments_parent` (`parent_comment_id`),
  KEY `idx_community_post_comments_post_id` (`post_id`, `created_at`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_hashtags` (
  `post_id` BINARY(16) NOT NULL,
  `hashtag_id` BINARY(16) NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`post_id`, `hashtag_id`),
  KEY `idx_community_post_hashtags_hashtag_id` (`hashtag_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_likes` (
  `post_id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`post_id`, `user_id`),
  KEY `idx_community_post_likes_user_id` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_media` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `post_id` BINARY(16) NOT NULL,
  `media_file_id` BINARY(16) NOT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `caption` VARCHAR(500) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_community_post_media_media_file_id` (`media_file_id`),
  UNIQUE KEY `uq_community_post_media_post_sort` (`post_id`, `sort_order`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_retrips` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `post_id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `new_trip_id` BINARY(16) NOT NULL,
  `snapshot_version` INT NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_community_post_retrips_created_at` (`created_at`),
  KEY `idx_community_post_retrips_post_id` (`post_id`),
  KEY `idx_community_post_retrips_user_id` (`user_id`),
  UNIQUE KEY `uq_community_post_retrips_new_trip_id` (`new_trip_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_snapshot_days` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `post_id` BINARY(16) NOT NULL,
  `group_type` VARCHAR(30) NOT NULL,
  `day_number` INT NULL,
  `date` DATE NULL,
  `title` VARCHAR(120) NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`),
  KEY `idx_community_post_snapshot_days_post_id` (`post_id`),
  KEY `idx_community_post_snapshot_days_post_sort` (`post_id`, `sort_order`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_snapshot_items` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `post_id` BINARY(16) NOT NULL,
  `snapshot_day_id` BINARY(16) NOT NULL,
  `sort_order` INT NOT NULL,
  `place_provider` VARCHAR(40) NULL,
  `external_place_id` VARCHAR(120) NULL,
  `source_status` VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
  `place_name` VARCHAR(240) NOT NULL,
  `address` TEXT NULL,
  `lat` DECIMAL(10,7) NULL,
  `lng` DECIMAL(10,7) NULL,
  `thumbnail_url` TEXT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_community_post_snapshot_items_day_sort` (`snapshot_day_id`, `sort_order`),
  KEY `idx_community_post_snapshot_items_post_id` (`post_id`),
  KEY `idx_community_post_snapshot_items_provider_external` (`place_provider`, `external_place_id`),
  KEY `idx_community_post_snapshot_items_snapshot_day_id` (`snapshot_day_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`post_snapshot_routes` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `post_id` BINARY(16) NOT NULL,
  `origin_snapshot_item_id` BINARY(16) NOT NULL,
  `destination_snapshot_item_id` BINARY(16) NOT NULL,
  `mode` VARCHAR(20) NOT NULL,
  `geometry_format` VARCHAR(30) NOT NULL DEFAULT 'GEOJSON',
  `geometry` JSON NOT NULL,
  `distance_meters` DECIMAL(12,2) NULL,
  `duration_seconds` DECIMAL(12,2) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_community_post_snapshot_routes_destination_item_id` (`destination_snapshot_item_id`),
  KEY `idx_community_post_snapshot_routes_origin_dest` (`origin_snapshot_item_id`, `destination_snapshot_item_id`),
  KEY `idx_community_post_snapshot_routes_origin_item_id` (`origin_snapshot_item_id`),
  KEY `idx_community_post_snapshot_routes_post_id` (`post_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`posts` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `source_trip_id` BINARY(16) NOT NULL,
  `source_trip_version` BIGINT NOT NULL,
  `published_by_user_id` BINARY(16) NOT NULL,
  `visibility` VARCHAR(20) NOT NULL DEFAULT 'PUBLIC',
  `title` VARCHAR(180) NOT NULL,
  `summary` VARCHAR(1000) NULL,
  `cover_media_file_id` BINARY(16) NULL,
  `snapshot_version` INT NOT NULL DEFAULT 1,
  `share_token_hash` VARCHAR(255) NULL,
  `share_token_created_at` DATETIME(6) NULL,
  `share_token_rotated_at` DATETIME(6) NULL,
  `moderation_status` VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
  `moderation_reason` VARCHAR(255) NULL,
  `published_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `deleted_at` DATETIME(6) NULL,
  `deleted_reason` VARCHAR(120) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `snapshot` JSON NOT NULL DEFAULT (CAST('{"days": [], "routes": [], "authorDisplay": null}' AS JSON)),
  PRIMARY KEY (`id`),
  KEY `idx_community_posts_deleted_at` (`deleted_at`),
  KEY `idx_community_posts_moderation_status` (`moderation_status`),
  KEY `idx_community_posts_public_feed` (`visibility`, `moderation_status`, `deleted_at`, `published_at` DESC),
  KEY `idx_community_posts_published_at` (`published_at` DESC),
  KEY `idx_community_posts_published_by_user_id` (`published_by_user_id`),
  KEY `idx_community_posts_source_trip_id` (`source_trip_id`),
  KEY `idx_community_posts_visibility` (`visibility`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`report_reasons` (
  `code` VARCHAR(40) NOT NULL,
  `display_name` VARCHAR(100) NOT NULL,
  `is_active` BOOLEAN NOT NULL DEFAULT true,
  `sort_order` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`code`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`thread_likes` (
  `thread_id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`thread_id`, `user_id`),
  KEY `idx_community_thread_likes_user` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`thread_media` (
  `thread_id` BINARY(16) NOT NULL,
  `media_file_id` BINARY(16) NOT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`thread_id`, `media_file_id`),
  KEY `idx_community_thread_media_file` (`media_file_id`),
  KEY `idx_community_thread_media_order` (`thread_id`, `sort_order`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`thread_replies` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `thread_id` BINARY(16) NOT NULL,
  `parent_reply_id` BINARY(16) NULL,
  `author_user_id` BINARY(16) NOT NULL,
  `content` MEDIUMTEXT NOT NULL,
  `depth` INT NOT NULL DEFAULT 0,
  `moderation_status` VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
  `moderation_reason` VARCHAR(255) NULL,
  `moderated_by_user_id` BINARY(16) NULL,
  `moderated_at` DATETIME(6) NULL,
  `deleted_at` DATETIME(6) NULL,
  `deleted_reason` VARCHAR(120) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `community_thread_replies_content_length_check` CHECK (((char_length(content) >= 1) AND (char_length(content) <= 500))),
  CONSTRAINT `community_thread_replies_depth_check` CHECK ((((depth = 0) AND (parent_reply_id IS NULL)) OR ((depth = 1) AND (parent_reply_id IS NOT NULL)))),
  CONSTRAINT `community_thread_replies_moderation_status_check` CHECK (((moderation_status) IN ('VISIBLE', 'HIDDEN', 'DELETED'))),
  KEY `idx_community_thread_replies_author` (`author_user_id`),
  KEY `idx_community_thread_replies_parent` (`parent_reply_id`, `created_at`),
  KEY `idx_community_thread_replies_thread` (`thread_id`, `created_at`, `id`)
) ENGINE = InnoDB;

CREATE TABLE `community`.`threads` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `author_user_id` BINARY(16) NOT NULL,
  `content` MEDIUMTEXT NOT NULL,
  `moderation_status` VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
  `moderation_reason` VARCHAR(255) NULL,
  `moderated_by_user_id` BINARY(16) NULL,
  `moderated_at` DATETIME(6) NULL,
  `deleted_at` DATETIME(6) NULL,
  `deleted_reason` VARCHAR(120) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `community_threads_content_length_check` CHECK (((char_length(content) >= 1) AND (char_length(content) <= 500))),
  CONSTRAINT `community_threads_moderation_status_check` CHECK (((moderation_status) IN ('VISIBLE', 'HIDDEN', 'DELETED'))),
  KEY `idx_community_threads_author` (`author_user_id`, `created_at` DESC),
  KEY `idx_community_threads_deleted_at` (`deleted_at`),
  KEY `idx_community_threads_feed` (`moderation_status`, `created_at` DESC, `id` DESC)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `geo` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `geo`.`legal_region_sync_logs` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `source` VARCHAR(50) NOT NULL,
  `source_file_name` VARCHAR(255) NULL,
  `total_count` INT NOT NULL DEFAULT 0,
  `inserted_count` INT NOT NULL DEFAULT 0,
  `updated_count` INT NOT NULL DEFAULT 0,
  `deactivated_count` INT NOT NULL DEFAULT 0,
  `started_at` DATETIME(6) NOT NULL,
  `finished_at` DATETIME(6) NULL,
  `status` VARCHAR(20) NOT NULL,
  `error_message` MEDIUMTEXT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `legal_region_sync_logs_deactivated_count_check` CHECK ((deactivated_count >= 0)),
  CONSTRAINT `legal_region_sync_logs_inserted_count_check` CHECK ((inserted_count >= 0)),
  CONSTRAINT `legal_region_sync_logs_status_check` CHECK (((status) IN ('SUCCESS', 'FAILED'))),
  CONSTRAINT `legal_region_sync_logs_total_count_check` CHECK ((total_count >= 0)),
  CONSTRAINT `legal_region_sync_logs_updated_count_check` CHECK ((updated_count >= 0)),
  KEY `legal_region_sync_logs_source_idx` (`source`),
  KEY `legal_region_sync_logs_started_at_idx` (`started_at`),
  KEY `legal_region_sync_logs_status_idx` (`status`)
) ENGINE = InnoDB;

CREATE TABLE `geo`.`legal_regions` (
  `code` VARCHAR(10) NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `full_name` VARCHAR(200) NOT NULL,
  `level` VARCHAR(20) NOT NULL,
  `parent_code` VARCHAR(10) NULL,
  `sido_code` VARCHAR(2) NOT NULL,
  `sigungu_code` VARCHAR(5) NULL,
  `eupmyeondong_code` VARCHAR(8) NULL,
  `raw_status` VARCHAR(10) NOT NULL,
  `is_active` BOOLEAN NOT NULL DEFAULT true,
  `synced_at` DATETIME(6) NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`code`),
  CONSTRAINT `legal_regions_code_length_check` CHECK ((char_length((code)) = 10)),
  CONSTRAINT `legal_regions_level_check` CHECK (((level) IN ('SIDO', 'SIGUNGU', 'EUPMYEONDONG'))),
  KEY `legal_regions_is_active_idx` (`is_active`),
  KEY `legal_regions_level_is_active_idx` (`level`, `is_active`),
  KEY `legal_regions_parent_code_idx` (`parent_code`),
  KEY `legal_regions_sido_code_idx` (`sido_code`),
  KEY `legal_regions_sigungu_code_idx` (`sigungu_code`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `itinerary` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `itinerary`.`itinerary_days` (
  `id` BINARY(16) NOT NULL,
  `trip_id` BINARY(16) NOT NULL,
  `group_type` VARCHAR(30) NOT NULL DEFAULT 'DAY',
  `day_number` INT NULL,
  `date` DATE NULL,
  `title` VARCHAR(120) NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(6) NOT NULL,
  `updated_at` DATETIME(6) NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `itinerary_days_day_number_check` CHECK (((((group_type) = 'DAY') AND (day_number IS NOT NULL)) OR (((group_type) = 'UNSCHEDULED') AND (day_number IS NULL)))),
  CONSTRAINT `itinerary_days_group_type_check` CHECK (((group_type) IN ('DAY', 'UNSCHEDULED'))),
  UNIQUE KEY `itinerary_days_trip_group_day_unique` (`trip_id`, `group_type`, (COALESCE(day_number, -1))),
  KEY `itinerary_days_trip_id_idx` (`trip_id`),
  KEY `itinerary_days_trip_sort_order_idx` (`trip_id`, `sort_order`)
) ENGINE = InnoDB;

CREATE TABLE `itinerary`.`itinerary_items` (
  `id` BINARY(16) NOT NULL,
  `trip_id` BINARY(16) NOT NULL,
  `itinerary_day_id` BINARY(16) NOT NULL,
  `sort_order` INT NOT NULL,
  `item_type` VARCHAR(30) NOT NULL DEFAULT 'PLACE',
  `place_provider` VARCHAR(40) NULL,
  `external_place_id` VARCHAR(120) NULL,
  `place_name` VARCHAR(240) NOT NULL,
  `address` TEXT NULL,
  `lat` DECIMAL(10,7) NULL,
  `lng` DECIMAL(10,7) NULL,
  `thumbnail_url` TEXT NULL,
  `source_status` VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
  `created_by_user_id` BINARY(16) NULL,
  `updated_by_user_id` BINARY(16) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL,
  `updated_at` DATETIME(6) NOT NULL,
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `itinerary_items_item_type_check` CHECK (((item_type) IN ('PLACE', 'CUSTOM_PLACE'))),
  CONSTRAINT `itinerary_items_place_ref_check` CHECK (((((item_type) = 'PLACE') AND (place_provider IS NOT NULL) AND (external_place_id IS NOT NULL)) OR ((item_type) = 'CUSTOM_PLACE'))),
  CONSTRAINT `itinerary_items_source_status_check` CHECK (((source_status) IN ('AVAILABLE', 'DELETED', 'UNKNOWN'))),
  KEY `itinerary_items_day_id_idx` (`itinerary_day_id`),
  KEY `itinerary_items_day_sort_order_idx` (`itinerary_day_id`, `sort_order`),
  KEY `itinerary_items_deleted_at_idx` (`deleted_at`),
  KEY `itinerary_items_place_ref_idx` (`place_provider`, `external_place_id`),
  KEY `itinerary_items_trip_id_idx` (`trip_id`)
) ENGINE = InnoDB;

CREATE TABLE `itinerary`.`map_drawings` (
  `id` BINARY(16) NOT NULL,
  `trip_id` BINARY(16) NOT NULL,
  `itinerary_day_id` BINARY(16) NULL,
  `drawing_type` VARCHAR(30) NOT NULL,
  `geometry_format` VARCHAR(30) NOT NULL DEFAULT 'GEOJSON',
  `geometry` JSON NOT NULL,
  `style` JSON NULL,
  `label` VARCHAR(160) NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `version` BIGINT NOT NULL DEFAULT 0,
  `created_by_user_id` BINARY(16) NOT NULL,
  `updated_by_user_id` BINARY(16) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL,
  `updated_at` DATETIME(6) NOT NULL,
  `deleted_at` DATETIME(6) NULL,
  `media_file_id` BINARY(16) NULL,
  `sticker_code` VARCHAR(80) NULL,
  `transform` JSON NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `map_drawings_drawing_type_check` CHECK (((drawing_type) IN ('FREEHAND', 'LINE', 'POLYGON', 'MARKER', 'TEXT', 'STICKER', 'IMAGE'))),
  CONSTRAINT `map_drawings_geometry_format_check` CHECK (((geometry_format) = 'GEOJSON')),
  CONSTRAINT `map_drawings_object_fields_check` CHECK (((((drawing_type) = 'STICKER') AND (sticker_code IS NOT NULL) AND (media_file_id IS NULL) AND (transform IS NOT NULL)) OR (((drawing_type) = 'IMAGE') AND (media_file_id IS NOT NULL) AND (sticker_code IS NULL) AND (transform IS NOT NULL)) OR (((drawing_type) NOT IN ('STICKER', 'IMAGE')) AND (media_file_id IS NULL) AND (sticker_code IS NULL) AND (transform IS NULL)))),
  CONSTRAINT `map_drawings_version_check` CHECK ((version >= 0)),
  KEY `map_drawings_created_by_user_id_idx` (`created_by_user_id`),
  KEY `map_drawings_deleted_at_idx` (`deleted_at`),
  KEY `map_drawings_drawing_type_idx` (`drawing_type`),
  KEY `map_drawings_itinerary_day_id_idx` (`itinerary_day_id`),
  KEY `map_drawings_media_file_id_idx` (`media_file_id`),
  KEY `map_drawings_trip_id_idx` (`trip_id`),
  KEY `map_drawings_trip_sort_order_idx` (`trip_id`, `sort_order`)
) ENGINE = InnoDB;

CREATE TABLE `itinerary`.`route_match_requests` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `trip_id` BINARY(16) NOT NULL,
  `trip_route_id` BINARY(16) NULL,
  `origin_itinerary_item_id` BINARY(16) NOT NULL,
  `destination_itinerary_item_id` BINARY(16) NOT NULL,
  `requested_by_user_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL DEFAULT 'MAPBOX',
  `provider_profile` VARCHAR(80) NOT NULL,
  `input_coordinates` JSON NOT NULL,
  `radiuses` JSON NULL,
  `tidy` BOOLEAN NOT NULL DEFAULT false,
  `request_hash` VARCHAR(128) NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  `confidence` DOUBLE NULL,
  `distance_meters` DOUBLE NULL,
  `duration_seconds` DOUBLE NULL,
  `tracepoints` JSON NULL,
  `matchings_metadata` JSON NULL,
  `error_code` VARCHAR(80) NULL,
  `error_message` MEDIUMTEXT NULL,
  `created_at` DATETIME(6) NOT NULL,
  `completed_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `route_match_requests_distinct_items_check` CHECK ((origin_itinerary_item_id <> destination_itinerary_item_id)),
  CONSTRAINT `route_match_requests_provider_check` CHECK (((provider) = 'MAPBOX')),
  CONSTRAINT `route_match_requests_status_check` CHECK (((status) IN ('PENDING', 'SUCCEEDED', 'FAILED', 'FALLBACK'))),
  KEY `route_match_requests_request_hash_idx` (`request_hash`),
  KEY `route_match_requests_requested_by_user_id_idx` (`requested_by_user_id`),
  KEY `route_match_requests_status_idx` (`status`),
  KEY `route_match_requests_trip_id_idx` (`trip_id`),
  KEY `route_match_requests_trip_route_id_idx` (`trip_route_id`)
) ENGINE = InnoDB;

CREATE TABLE `itinerary`.`trip_routes` (
  `id` BINARY(16) NOT NULL,
  `trip_id` BINARY(16) NOT NULL,
  `origin_itinerary_item_id` BINARY(16) NOT NULL,
  `destination_itinerary_item_id` BINARY(16) NOT NULL,
  `mode` VARCHAR(20) NOT NULL,
  `provider` VARCHAR(40) NOT NULL DEFAULT 'MAPBOX',
  `provider_profile` VARCHAR(80) NOT NULL,
  `geometry_format` VARCHAR(30) NOT NULL DEFAULT 'GEOJSON',
  `geometry` JSON NOT NULL,
  `distance_meters` DECIMAL(12,2) NULL,
  `duration_seconds` DECIMAL(12,2) NULL,
  `confidence` DECIMAL(5,4) NULL,
  `created_by_user_id` BINARY(16) NULL,
  `updated_by_user_id` BINARY(16) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL,
  `updated_at` DATETIME(6) NOT NULL,
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `trip_routes_distinct_items_check` CHECK ((origin_itinerary_item_id <> destination_itinerary_item_id)),
  CONSTRAINT `trip_routes_geometry_format_check` CHECK (((geometry_format) = 'GEOJSON')),
  CONSTRAINT `trip_routes_mode_check` CHECK (((mode) IN ('DRIVING', 'WALKING', 'CYCLING'))),
  KEY `trip_routes_deleted_at_idx` (`deleted_at`),
  KEY `trip_routes_destination_itinerary_item_id_idx` (`destination_itinerary_item_id`),
  KEY `trip_routes_origin_destination_idx` (`origin_itinerary_item_id`, `destination_itinerary_item_id`),
  KEY `trip_routes_origin_itinerary_item_id_idx` (`origin_itinerary_item_id`),
  KEY `trip_routes_trip_id_idx` (`trip_id`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `media` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `media`.`media_files` (
  `id` BINARY(16) NOT NULL,
  `owner_user_id` BINARY(16) NULL,
  `storage_provider` VARCHAR(40) NOT NULL DEFAULT 'S3_COMPATIBLE',
  `bucket` VARCHAR(120) NOT NULL,
  `object_key` VARCHAR(512) NOT NULL,
  `public_url` TEXT NULL,
  `mime_type` VARCHAR(120) NULL,
  `byte_size` BIGINT NULL,
  `width` INT NULL,
  `height` INT NULL,
  `linked_resource_type` VARCHAR(60) NULL,
  `linked_resource_id` BINARY(16) NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME(6) NOT NULL,
  `deleted_at` DATETIME(6) NULL,
  `purge_after_at` DATETIME(6) NULL,
  `purged_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `media_files_status_check` CHECK (((status) IN ('ACTIVE', 'DELETED', 'PURGED'))),
  UNIQUE KEY `media_files_bucket_object_key_unique` (`bucket`, `object_key`),
  KEY `media_files_linked_resource_idx` (`linked_resource_type`, `linked_resource_id`),
  KEY `media_files_owner_user_id_idx` (`owner_user_id`),
  KEY `media_files_status_idx` (`status`)
) ENGINE = InnoDB;

CREATE TABLE `media`.`upload_intents` (
  `id` BINARY(16) NOT NULL,
  `owner_user_id` BINARY(16) NOT NULL,
  `object_key` VARCHAR(512) NOT NULL,
  `status` VARCHAR(20) NOT NULL,
  `media_file_id` BINARY(16) NULL,
  `expires_at` DATETIME(6) NOT NULL,
  `created_at` DATETIME(6) NOT NULL,
  `completed_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `upload_intents_object_key_key` (`object_key`),
  CONSTRAINT `media_upload_intents_status_check` CHECK (((status) IN ('PENDING', 'PURGING', 'COMPLETED', 'PURGED'))),
  KEY `media_upload_intents_cleanup_idx` (`status`, `expires_at`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `notification` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `notification`.`notifications` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `recipient_user_id` BINARY(16) NOT NULL,
  `actor_user_id` BINARY(16) NULL,
  `trip_id` BINARY(16) NULL,
  `type` VARCHAR(60) NOT NULL,
  `title` VARCHAR(160) NOT NULL,
  `body` TEXT NULL,
  `payload` JSON NULL,
  `read_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_notification_notifications_recipient_created` (`recipient_user_id`, `created_at`),
  KEY `idx_notification_notifications_recipient_read` (`recipient_user_id`, `read_at`),
  KEY `idx_notification_notifications_trip_id` (`trip_id`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `ops` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `ops`.`audit_logs` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `actor_user_id` BINARY(16) NULL,
  `action` VARCHAR(120) NOT NULL,
  `target_type` VARCHAR(80) NULL,
  `target_id` BINARY(16) NULL,
  `ip_address` VARCHAR(64) NULL,
  `user_agent` TEXT NULL,
  `metadata` JSON NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_ops_audit_logs_action` (`action`),
  KEY `idx_ops_audit_logs_actor_user_id` (`actor_user_id`),
  KEY `idx_ops_audit_logs_created_at` (`created_at`),
  KEY `idx_ops_audit_logs_target_type_id` (`target_type`, `target_id`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `planning` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `planning`.`checklist_item_member_statuses` (
  `checklist_item_id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `is_completed` BOOLEAN NOT NULL DEFAULT false,
  `completed_at` DATETIME(6) NULL,
  `updated_by_user_id` BINARY(16) NULL,
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`checklist_item_id`, `user_id`),
  KEY `idx_planning_checklist_item_member_statuses_is_completed` (`is_completed`),
  KEY `idx_planning_checklist_item_member_statuses_updated_at` (`updated_at`),
  KEY `idx_planning_checklist_item_member_statuses_user_id` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `planning`.`checklist_items` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `checklist_id` BINARY(16) NOT NULL,
  `sort_order` INT NOT NULL,
  `content` MEDIUMTEXT NOT NULL,
  `created_by_user_id` BINARY(16) NULL,
  `updated_by_user_id` BINARY(16) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_planning_checklist_items_checklist_id` (`checklist_id`),
  KEY `idx_planning_checklist_items_checklist_sort` (`checklist_id`, `sort_order`),
  KEY `idx_planning_checklist_items_deleted_at` (`deleted_at`)
) ENGINE = InnoDB;

CREATE TABLE `planning`.`checklists` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `trip_id` BINARY(16) NOT NULL,
  `scope_type` VARCHAR(20) NOT NULL,
  `itinerary_day_id` BINARY(16) NULL,
  `title` VARCHAR(120) NULL,
  `created_by_user_id` BINARY(16) NULL,
  `updated_by_user_id` BINARY(16) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  KEY `idx_planning_checklists_itinerary_day_id` (`itinerary_day_id`),
  KEY `idx_planning_checklists_trip_id` (`trip_id`),
  UNIQUE KEY `uq_planning_checklists_trip_scope_day` ((CASE WHEN ((itinerary_day_id IS NOT NULL) AND (deleted_at IS NULL)) THEN trip_id END), `scope_type`, `itinerary_day_id`),
  UNIQUE KEY `uq_planning_checklists_trip_scope_nullday` ((CASE WHEN ((itinerary_day_id IS NULL) AND (deleted_at IS NULL)) THEN trip_id END), `scope_type`)
) ENGINE = InnoDB;

CREATE TABLE `planning`.`trip_notes` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `trip_id` BINARY(16) NOT NULL,
  `scope_type` VARCHAR(20) NOT NULL,
  `itinerary_day_id` BINARY(16) NULL,
  `content` MEDIUMTEXT NOT NULL DEFAULT (''),
  `created_by_user_id` BINARY(16) NULL,
  `updated_by_user_id` BINARY(16) NULL,
  `deleted_by_user_id` BINARY(16) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `deleted_at` DATETIME(6) NULL,
  `version` BIGINT NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  KEY `idx_planning_trip_notes_itinerary_day_id` (`itinerary_day_id`),
  KEY `idx_planning_trip_notes_trip_id` (`trip_id`),
  UNIQUE KEY `uq_planning_trip_notes_trip_scope_day` ((CASE WHEN ((itinerary_day_id IS NOT NULL) AND (deleted_at IS NULL)) THEN trip_id END), `scope_type`, `itinerary_day_id`),
  UNIQUE KEY `uq_planning_trip_notes_trip_scope_nullday` ((CASE WHEN ((itinerary_day_id IS NULL) AND (deleted_at IS NULL)) THEN trip_id END), `scope_type`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `preference` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `preference`.`onboarding_survey_places` (
  `survey_version_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `sort_order` INT NOT NULL,
  PRIMARY KEY (`survey_version_id`, `provider`, `external_place_id`),
  UNIQUE KEY `uq_onboarding_survey_place_order` (`survey_version_id`, `sort_order`),
  CONSTRAINT `chk_onboarding_survey_place_order` CHECK (((sort_order >= 1) AND (sort_order <= 10)))
) ENGINE = InnoDB;

CREATE TABLE `preference`.`onboarding_survey_versions` (
  `id` BINARY(16) NOT NULL,
  `code` VARCHAR(80) NOT NULL,
  `required_place_count` INT NOT NULL DEFAULT 10,
  `status` VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `activated_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `onboarding_survey_versions_code_key` (`code`),
  CONSTRAINT `chk_onboarding_survey_version_count` CHECK ((required_place_count = 10)),
  CONSTRAINT `chk_onboarding_survey_version_status` CHECK (((status) IN ('DRAFT', 'ACTIVE', 'RETIRED'))),
  UNIQUE KEY `uq_onboarding_survey_single_active` ((CASE WHEN ((status) = 'ACTIVE') THEN status END))
) ENGINE = InnoDB;

CREATE TABLE `preference`.`place_tag_enrichment_candidates` (
  `id` BINARY(16) NOT NULL,
  `enrichment_id` BINARY(16) NOT NULL,
  `candidate_code` VARCHAR(80) NOT NULL,
  `matched_tag_id` BINARY(16) NULL,
  `confidence` DECIMAL(5,4) NULL,
  `weight` DECIMAL(8,4) NULL,
  `selection_score` DECIMAL(8,6) NULL,
  `status` VARCHAR(40) NOT NULL,
  `rationale` TEXT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_place_tag_enrichment_candidates_status` CHECK (((status) IN ('SELECTED', 'REJECTED_OUT_OF_DICTIONARY', 'REJECTED_LOW_CONFIDENCE', 'REJECTED_LOW_SCORE', 'REJECTED_DUPLICATE', 'REJECTED_LIMIT'))),
  KEY `idx_place_tag_enrichment_candidates_code` (`candidate_code`),
  KEY `idx_place_tag_enrichment_candidates_enrichment` (`enrichment_id`),
  KEY `idx_place_tag_enrichment_candidates_matched_tag` (`matched_tag_id`),
  KEY `idx_place_tag_enrichment_candidates_status` (`status`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`place_tag_enrichment_tags` (
  `enrichment_id` BINARY(16) NOT NULL,
  `tag_id` BINARY(16) NOT NULL,
  `confidence` DECIMAL(5,4) NOT NULL,
  `weight` DECIMAL(8,4) NOT NULL,
  `preference_discrimination_snapshot` DECIMAL(8,6) NULL,
  `selection_score` DECIMAL(8,6) NULL,
  `rank_order` INT NOT NULL,
  `tag_statistic_run_id` BINARY(16) NULL,
  `rationale` TEXT NULL,
  PRIMARY KEY (`enrichment_id`, `tag_id`),
  KEY `idx_place_tag_enrichment_tags_rank` (`rank_order`),
  KEY `idx_place_tag_enrichment_tags_statistic_run` (`tag_statistic_run_id`),
  KEY `idx_place_tag_enrichment_tags_tag` (`tag_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`place_tag_enrichments` (
  `id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `source_modified_at` DATETIME(6) NULL,
  `source_hash` VARCHAR(128) NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  `model_provider` VARCHAR(80) NULL,
  `model_name` VARCHAR(120) NULL,
  `prompt_version` VARCHAR(80) NULL,
  `tag_dictionary_version` VARCHAR(80) NULL,
  `selection_policy_version` VARCHAR(80) NULL,
  `tag_statistic_run_id` BINARY(16) NULL,
  `candidate_count` INT NOT NULL DEFAULT 0,
  `selected_count` INT NOT NULL DEFAULT 0,
  `error_message` MEDIUMTEXT NULL,
  `enriched_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_place_tag_enrichments_status` CHECK (((status) IN ('PENDING', 'SUCCEEDED', 'FAILED', 'STALE'))),
  KEY `idx_place_tag_enrichments_enriched_at` (`enriched_at`),
  KEY `idx_place_tag_enrichments_place` (`provider`, `external_place_id`),
  KEY `idx_place_tag_enrichments_source_hash` (`source_hash`),
  KEY `idx_place_tag_enrichments_statistic_run` (`tag_statistic_run_id`),
  KEY `idx_place_tag_enrichments_status` (`status`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`preference_tags` (
  `id` BINARY(16) NOT NULL,
  `code` VARCHAR(80) NOT NULL,
  `display_name` VARCHAR(120) NOT NULL,
  `group_code` VARCHAR(80) NOT NULL,
  `tag_type` VARCHAR(20) NOT NULL DEFAULT 'TAG',
  `parent_tag_id` BINARY(16) NULL,
  `description` TEXT NULL,
  `is_selectable` BOOLEAN NOT NULL DEFAULT true,
  `is_active` BOOLEAN NOT NULL DEFAULT true,
  `dictionary_version` VARCHAR(80) NOT NULL DEFAULT 'preference-tags-v1',
  `sort_order` INT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `preference_tags_code_key` (`code`),
  CONSTRAINT `chk_preference_tags_tag_type` CHECK (((tag_type) IN ('GROUP', 'TAG'))),
  KEY `idx_preference_tags_active` (`is_active`),
  KEY `idx_preference_tags_dictionary_version` (`dictionary_version`),
  KEY `idx_preference_tags_group_code` (`group_code`),
  KEY `idx_preference_tags_parent` (`parent_tag_id`),
  KEY `idx_preference_tags_selectable` (`is_selectable`),
  KEY `idx_preference_tags_tag_type` (`tag_type`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`synthetic_persona_tag_preferences` (
  `persona_id` BINARY(16) NOT NULL,
  `tag_id` BINARY(16) NOT NULL,
  `preference_type` VARCHAR(30) NOT NULL,
  `preference_strength` DECIMAL(8,4) NOT NULL,
  PRIMARY KEY (`persona_id`, `tag_id`),
  CONSTRAINT `chk_synthetic_persona_tag_preferences_type` CHECK (((preference_type) IN ('HARD_LIKE', 'HARD_DISLIKE', 'SOFT_LIKE', 'SOFT_DISLIKE', 'NEUTRAL'))),
  KEY `idx_synthetic_persona_tag_preferences_tag` (`tag_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`synthetic_personas` (
  `id` BINARY(16) NOT NULL,
  `persona_key` VARCHAR(80) NOT NULL,
  `display_name` VARCHAR(120) NOT NULL,
  `description` TEXT NOT NULL,
  `generator_version` VARCHAR(80) NOT NULL,
  `seed` BIGINT NOT NULL,
  `noise_rate` DECIMAL(5,4) NOT NULL,
  `is_active` BOOLEAN NOT NULL DEFAULT true,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_synthetic_personas_version_key` (`generator_version`, `persona_key`),
  CONSTRAINT `chk_synthetic_personas_noise_rate` CHECK (((noise_rate >= (0)) AND (noise_rate <= 0.05))),
  KEY `idx_synthetic_personas_version_active` (`generator_version`, `is_active`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`synthetic_swipe_events` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `persona_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `reaction` VARCHAR(20) NOT NULL,
  `place_tag_enrichment_id` BINARY(16) NULL,
  `generator_version` VARCHAR(80) NOT NULL,
  `seed` BIGINT NOT NULL,
  `persona_place_score` DECIMAL(10,6) NULL,
  `generated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `source` VARCHAR(30) NOT NULL DEFAULT 'SYNTHETIC_PERSONA',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_synthetic_swipe_events_generation` (`persona_id`, `provider`, `external_place_id`, `generator_version`, `seed`),
  CONSTRAINT `chk_synthetic_swipe_events_reaction` CHECK (((reaction) IN ('LIKE', 'NOPE', 'SUPER_LIKE'))),
  CONSTRAINT `chk_synthetic_swipe_events_source` CHECK (((source) = 'SYNTHETIC_PERSONA')),
  KEY `idx_synthetic_swipe_events_persona` (`persona_id`),
  KEY `idx_synthetic_swipe_events_place` (`provider`, `external_place_id`),
  KEY `idx_synthetic_swipe_events_version_reaction` (`generator_version`, `reaction`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`tag_statistic_runs` (
  `id` BINARY(16) NOT NULL,
  `source` VARCHAR(30) NOT NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  `alpha` DECIMAL(8,4) NOT NULL DEFAULT 100,
  `global_positive_rate` DECIMAL(8,6) NULL,
  `total_reaction_count` BIGINT NOT NULL DEFAULT 0,
  `positive_reaction_count` BIGINT NOT NULL DEFAULT 0,
  `generator_version` VARCHAR(80) NULL,
  `error_message` MEDIUMTEXT NULL,
  `is_serving` BOOLEAN NOT NULL DEFAULT false,
  `started_at` DATETIME(6) NULL,
  `completed_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_tag_statistic_runs_alpha` CHECK ((alpha > (0))),
  CONSTRAINT `chk_tag_statistic_runs_global_positive_rate` CHECK (((global_positive_rate IS NULL) OR ((global_positive_rate >= (0)) AND (global_positive_rate <= (1))))),
  CONSTRAINT `chk_tag_statistic_runs_source` CHECK (((source) IN ('AI_ONLY_DEFAULT', 'SYNTHETIC_PERSONA', 'REAL_USER'))),
  CONSTRAINT `chk_tag_statistic_runs_status` CHECK (((status) IN ('PENDING', 'RUNNING', 'SUCCEEDED', 'FAILED', 'ARCHIVED'))),
  KEY `idx_tag_statistic_runs_source` (`source`),
  KEY `idx_tag_statistic_runs_status` (`status`),
  UNIQUE KEY `uq_tag_statistic_runs_one_serving` ((CASE WHEN (is_serving = true) THEN is_serving END))
) ENGINE = InnoDB;

CREATE TABLE `preference`.`tag_statistics` (
  `run_id` BINARY(16) NOT NULL,
  `tag_id` BINARY(16) NOT NULL,
  `preference_discrimination` DECIMAL(8,6) NOT NULL,
  `smoothed_positive_rate` DECIMAL(8,6) NULL,
  `positive_count` BIGINT NOT NULL DEFAULT 0,
  `reaction_count` BIGINT NOT NULL DEFAULT 0,
  `calculated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`run_id`, `tag_id`),
  CONSTRAINT `chk_tag_statistics_counts` CHECK (((positive_count >= 0) AND (reaction_count >= positive_count))),
  CONSTRAINT `chk_tag_statistics_discrimination` CHECK (((preference_discrimination >= (0)) AND (preference_discrimination <= (1)))),
  CONSTRAINT `chk_tag_statistics_smoothed_positive_rate` CHECK (((smoothed_positive_rate IS NULL) OR ((smoothed_positive_rate >= (0)) AND (smoothed_positive_rate <= (1))))),
  KEY `idx_tag_statistics_discrimination` (`preference_discrimination`),
  KEY `idx_tag_statistics_tag` (`tag_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`user_onboarding_responses` (
  `user_id` BINARY(16) NOT NULL,
  `survey_version_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `reaction` VARCHAR(20) NOT NULL,
  `responded_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`user_id`, `survey_version_id`, `provider`, `external_place_id`),
  CONSTRAINT `chk_user_onboarding_response_reaction` CHECK (((reaction) IN ('LIKE', 'NOPE', 'SUPER_LIKE'))),
  KEY `idx_user_onboarding_responses_survey` (`survey_version_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`user_place_reactions` (
  `id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `reaction` VARCHAR(20) NOT NULL,
  `reaction_count` INT NOT NULL DEFAULT 1,
  `first_reacted_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `last_reacted_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `source_modified_at` DATETIME(6) NULL,
  `place_tag_enrichment_id` BINARY(16) NULL,
  `last_source` VARCHAR(30) NOT NULL DEFAULT 'HOME_BACKGROUND',
  `last_source_resource_id` VARCHAR(160) NULL,
  `evidence_multiplier` DECIMAL(4,2) NOT NULL DEFAULT 1.0,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_user_place_reactions_place` (`user_id`, `provider`, `external_place_id`),
  CONSTRAINT `chk_user_place_reactions_evidence_multiplier` CHECK (((evidence_multiplier >= 1.0) AND (evidence_multiplier <= 3.0))),
  CONSTRAINT `chk_user_place_reactions_reaction` CHECK (((reaction) IN ('LIKE', 'NOPE', 'SUPER_LIKE'))),
  CONSTRAINT `chk_user_place_reactions_source` CHECK (((last_source) IN ('ONBOARDING', 'HOME_BACKGROUND', 'TRIP_VOTE'))),
  KEY `idx_user_place_reactions_place` (`provider`, `external_place_id`),
  KEY `idx_user_place_reactions_reaction` (`reaction`),
  KEY `idx_user_place_reactions_user` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`user_place_vote_evidences` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `vote_session_id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `sticker_count` INT NOT NULL,
  `source` VARCHAR(20) NOT NULL DEFAULT 'TRIP_VOTE',
  `place_tag_enrichment_id` BINARY(16) NULL,
  `evidence_units` DECIMAL(16,8) NOT NULL,
  `calculation_version` VARCHAR(80) NOT NULL,
  `applied_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `user_place_vote_evidences_source_check` CHECK (((source) = 'TRIP_VOTE')),
  CONSTRAINT `user_place_vote_evidences_sticker_count_check` CHECK ((sticker_count >= 1)),
  KEY `idx_user_place_vote_evidences_place` (`provider`, `external_place_id`),
  KEY `idx_user_place_vote_evidences_user` (`user_id`),
  UNIQUE KEY `uq_user_place_vote_evidences_session_user_place` (`vote_session_id`, `user_id`, `provider`, `external_place_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`user_preference_tag_weights` (
  `user_id` BINARY(16) NOT NULL,
  `tag_id` BINARY(16) NOT NULL,
  `positive_evidence` DECIMAL(16,8) NOT NULL DEFAULT 0,
  `negative_evidence` DECIMAL(16,8) NOT NULL DEFAULT 0,
  `preference_score` DECIMAL(8,6) NOT NULL DEFAULT 0.5,
  `like_count` INT NOT NULL DEFAULT 0,
  `super_like_count` INT NOT NULL DEFAULT 0,
  `nope_count` INT NOT NULL DEFAULT 0,
  `calculation_version` VARCHAR(80) NOT NULL DEFAULT 'preference-evidence-v1',
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `vote_evidence` DECIMAL(16,8) NOT NULL DEFAULT 0,
  `vote_place_count` INT NOT NULL DEFAULT 0,
  PRIMARY KEY (`user_id`, `tag_id`),
  CONSTRAINT `chk_user_preference_tag_weights_counts` CHECK (((like_count >= 0) AND (super_like_count >= 0) AND (nope_count >= 0))),
  CONSTRAINT `chk_user_preference_tag_weights_evidence` CHECK (((positive_evidence >= (0)) AND (negative_evidence >= (0)))),
  CONSTRAINT `chk_user_preference_tag_weights_score` CHECK (((preference_score >= (0)) AND (preference_score <= (1)))),
  KEY `idx_user_preference_tag_weights_score` (`preference_score`),
  KEY `idx_user_preference_tag_weights_tag` (`tag_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`user_saved_places` (
  `id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_user_saved_places_place` (`user_id`, `provider`, `external_place_id`),
  KEY `idx_user_saved_places_deleted_at` (`deleted_at`),
  KEY `idx_user_saved_places_place` (`provider`, `external_place_id`)
) ENGINE = InnoDB;

CREATE TABLE `preference`.`user_swipe_events` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BINARY(16) NOT NULL,
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `reaction` VARCHAR(20) NOT NULL,
  `previous_reaction` VARCHAR(20) NULL,
  `feed_context` JSON NULL,
  `source_modified_at` DATETIME(6) NULL,
  `place_tag_enrichment_id` BINARY(16) NULL,
  `occurred_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `source` VARCHAR(30) NOT NULL DEFAULT 'HOME_BACKGROUND',
  `source_resource_id` VARCHAR(160) NULL,
  `evidence_multiplier` DECIMAL(4,2) NOT NULL DEFAULT 1.0,
  PRIMARY KEY (`id`),
  CONSTRAINT `chk_user_swipe_events_evidence_multiplier` CHECK (((evidence_multiplier >= 1.0) AND (evidence_multiplier <= 3.0))),
  CONSTRAINT `chk_user_swipe_events_previous_reaction` CHECK (((previous_reaction IS NULL) OR ((previous_reaction) IN ('LIKE', 'NOPE', 'SUPER_LIKE')))),
  CONSTRAINT `chk_user_swipe_events_reaction` CHECK (((reaction) IN ('LIKE', 'NOPE', 'SUPER_LIKE'))),
  CONSTRAINT `chk_user_swipe_events_source` CHECK (((source) IN ('ONBOARDING', 'HOME_BACKGROUND', 'TRIP_VOTE'))),
  KEY `idx_user_swipe_events_occurred_at` (`occurred_at`),
  KEY `idx_user_swipe_events_place` (`provider`, `external_place_id`),
  KEY `idx_user_swipe_events_reaction` (`reaction`),
  KEY `idx_user_swipe_events_user` (`user_id`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `social` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `social`.`user_follows` (
  `follower_user_id` BINARY(16) NOT NULL,
  `following_user_id` BINARY(16) NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`follower_user_id`, `following_user_id`),
  CONSTRAINT `user_follows_no_self_check` CHECK ((follower_user_id <> following_user_id)),
  CONSTRAINT `user_follows_status_check` CHECK (((status) IN ('PENDING', 'ACTIVE', 'DELETED'))),
  KEY `idx_social_user_follows_following_status` (`following_user_id`, `status`),
  KEY `idx_social_user_follows_following_user_id` (`following_user_id`),
  KEY `idx_social_user_follows_status` (`status`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `tourism_source` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `tourism_source`.`attraction_images` (
  `id` BINARY(16) NOT NULL,
  `attraction_no` INT NOT NULL,
  `source_provider` VARCHAR(80) NOT NULL DEFAULT 'KTO',
  `source_type` VARCHAR(40) NOT NULL,
  `original_url` TEXT NULL,
  `storage_provider` VARCHAR(40) NULL,
  `bucket` VARCHAR(120) NULL,
  `object_key` VARCHAR(512) NULL,
  `public_url` TEXT NOT NULL,
  `display_order` INT NOT NULL DEFAULT 999,
  `width` INT NULL,
  `height` INT NULL,
  `checksum_sha256` VARCHAR(128) NULL,
  `is_active` BOOLEAN NOT NULL DEFAULT true,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `attraction_images_source_url` (`attraction_no`, `public_url`(255)),
  KEY `idx_attraction_images_display` (`attraction_no`, `is_active`, `display_order`, `created_at`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`attractions` (
  `no` INT NOT NULL AUTO_INCREMENT,
  `content_id` INT NOT NULL,
  `title` VARCHAR(500) NOT NULL,
  `content_type_id` INT NULL,
  `area_code` INT NULL,
  `si_gun_gu_code` INT NULL,
  `first_image1` TEXT NULL,
  `first_image2` TEXT NULL,
  `map_level` INT NULL,
  `latitude` DOUBLE NULL,
  `longitude` DOUBLE NULL,
  `tel` VARCHAR(80) NULL,
  `addr1` VARCHAR(300) NULL,
  `addr2` VARCHAR(300) NULL,
  `homepage` TEXT NULL,
  `overview` MEDIUMTEXT NULL,
  `source_hash` VARCHAR(128) NULL,
  `source_modified_at` DATETIME(6) NULL,
  `imported_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`no`),
  UNIQUE KEY `attractions_content_id_key` (`content_id`),
  KEY `idx_attractions_content_type` (`content_type_id`),
  KEY `idx_attractions_location` (`longitude`, `latitude`),
  KEY `idx_attractions_region` (`area_code`, `si_gun_gu_code`),
  KEY `idx_attractions_title` (`title`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`contenttypes` (
  `content_type_id` INT NOT NULL,
  `content_type_name` VARCHAR(100) NOT NULL,
  PRIMARY KEY (`content_type_id`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`contest_award_photo_matches` (
  `id` BINARY(16) NOT NULL,
  `photo_id` BINARY(16) NOT NULL,
  `attraction_no` INT NULL,
  `sido_code` INT NULL,
  `gugun_code` INT NULL,
  `match_scope` VARCHAR(30) NOT NULL,
  `match_status` VARCHAR(30) NOT NULL,
  `match_method` VARCHAR(40) NOT NULL,
  `confidence` DECIMAL(5,4) NULL,
  `is_selected` BOOLEAN NOT NULL DEFAULT false,
  `rationale` TEXT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_contest_award_photo_matches_attraction` (`attraction_no`, `match_scope`, `match_status`, `is_selected`),
  KEY `idx_contest_award_photo_matches_region` (`sido_code`, `gugun_code`, `match_scope`, `match_status`, `is_selected`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`contest_award_photos` (
  `id` BINARY(16) NOT NULL,
  `contest_id` BINARY(16) NULL,
  `award_year` INT NOT NULL,
  `award_name` VARCHAR(160) NULL,
  `award_rank` INT NOT NULL DEFAULT 999,
  `title` VARCHAR(240) NULL,
  `photographer_name` VARCHAR(120) NULL,
  `original_file_name` VARCHAR(500) NOT NULL,
  `extracted_region_text` VARCHAR(240) NULL,
  `storage_provider` VARCHAR(40) NOT NULL DEFAULT 'S3',
  `bucket` VARCHAR(120) NULL,
  `object_key` VARCHAR(512) NOT NULL,
  `public_url` TEXT NULL,
  `mime_type` VARCHAR(120) NULL,
  `byte_size` BIGINT NULL,
  `width` INT NULL,
  `height` INT NULL,
  `checksum_sha256` VARCHAR(128) NULL,
  `upload_status` VARCHAR(30) NOT NULL DEFAULT 'DOWNLOADED',
  `rights_status` VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW',
  `license_note` TEXT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_contest_award_photos_contest` (`contest_id`),
  KEY `idx_contest_award_photos_public_status` (`upload_status`, `rights_status`, `award_year`, `award_rank`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`guguns` (
  `sido_code` INT NOT NULL,
  `gugun_code` INT NOT NULL,
  `gugun_name` VARCHAR(120) NOT NULL,
  PRIMARY KEY (`sido_code`, `gugun_code`),
  KEY `idx_guguns_sido` (`sido_code`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`kto_responses` (
  `request_key` VARCHAR(2048) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `payload` JSON NULL,
  `fetched_at` DATETIME(6) NULL,
  `retry_after` DATETIME(6) NULL,
  `failure_count` INT NOT NULL DEFAULT 0,
  `source_modified_at` DATETIME(6) NULL,
  `refresh_requested` BOOLEAN NOT NULL DEFAULT false,
  PRIMARY KEY (`request_key`),
  CONSTRAINT `kto_responses_request_key_check` CHECK ((LOWER(request_key) NOT LIKE '%servicekey%')),
  KEY `kto_responses_fetched_at` (`fetched_at`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`photo_contests` (
  `id` BINARY(16) NOT NULL,
  `provider` VARCHAR(80) NOT NULL DEFAULT 'KTO_CONTENTS_LAB',
  `contest_name` VARCHAR(200) NOT NULL,
  `award_year` INT NOT NULL,
  `contest_round` VARCHAR(80) NULL,
  `source_url` TEXT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_photo_contests_award_year` (`award_year`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`place_accessibility_overrides` (
  `provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `opening_hours` TEXT NULL,
  `closed_days` TEXT NULL,
  `parking_type` VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN',
  `flags_csv` TEXT NOT NULL DEFAULT (''),
  `unavailable_flags_csv` TEXT NOT NULL DEFAULT (''),
  `source_name` VARCHAR(120) NOT NULL,
  `note` TEXT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`provider`, `external_place_id`),
  CONSTRAINT `chk_place_accessibility_overrides_parking_type` CHECK (((parking_type) IN ('FREE', 'PAID', 'MIXED', 'NONE', 'UNKNOWN'))),
  KEY `idx_place_accessibility_overrides_source` (`source_name`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`region_aliases` (
  `id` BINARY(16) NOT NULL,
  `alias` VARCHAR(120) NOT NULL,
  `normalized_alias` VARCHAR(120) NOT NULL,
  `sido_code` INT NULL,
  `gugun_code` INT NULL,
  `alias_type` VARCHAR(40) NOT NULL,
  `is_active` BOOLEAN NOT NULL DEFAULT true,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  KEY `idx_region_aliases_active` (`is_active`),
  KEY `idx_region_aliases_normalized_alias` (`normalized_alias`),
  KEY `idx_region_aliases_region` (`sido_code`, `gugun_code`)
) ENGINE = InnoDB;

CREATE TABLE `tourism_source`.`sidos` (
  `sido_code` INT NOT NULL,
  `sido_name` VARCHAR(120) NOT NULL,
  PRIMARY KEY (`sido_code`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `trip` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `trip`.`trip_invites` (
  `id` BINARY(16) NOT NULL,
  `trip_id` BINARY(16) NOT NULL,
  `created_by_user_id` BINARY(16) NOT NULL,
  `invitee_user_id` BINARY(16) NULL,
  `invite_code` VARCHAR(32) NOT NULL,
  `invite_token_hash` VARCHAR(255) NOT NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'PENDING',
  `expires_at` DATETIME(6) NULL,
  `accepted_by_user_id` BINARY(16) NULL,
  `accepted_at` DATETIME(6) NULL,
  `revoked_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `trip_invites_invite_token_hash_unique` (`invite_token_hash`),
  CONSTRAINT `trip_invites_invite_code_length_check` CHECK (((char_length((invite_code)) >= 4) AND (char_length((invite_code)) <= 32))),
  CONSTRAINT `trip_invites_status_check` CHECK (((status) IN ('PENDING', 'ACCEPTED', 'REVOKED', 'EXPIRED'))),
  KEY `trip_invites_invite_code_idx` (`invite_code`),
  KEY `trip_invites_invitee_user_id_idx` (`invitee_user_id`),
  KEY `trip_invites_status_idx` (`status`),
  KEY `trip_invites_trip_id_idx` (`trip_id`)
) ENGINE = InnoDB;

CREATE TABLE `trip`.`trip_members` (
  `id` BINARY(16) NOT NULL,
  `trip_id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `role` VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
  `status` VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  `joined_at` DATETIME(6) NOT NULL,
  `left_at` DATETIME(6) NULL,
  `removed_by_user_id` BINARY(16) NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `trip_members_trip_user_unique` (`trip_id`, `user_id`),
  CONSTRAINT `trip_members_role_check` CHECK (((role) = 'MEMBER')),
  CONSTRAINT `trip_members_status_check` CHECK (((status) IN ('ACTIVE', 'LEFT', 'REMOVED'))),
  KEY `trip_members_status_idx` (`status`),
  KEY `trip_members_trip_id_role_idx` (`trip_id`, `role`),
  KEY `trip_members_user_id_idx` (`user_id`)
) ENGINE = InnoDB;

CREATE TABLE `trip`.`trip_regions` (
  `trip_id` BINARY(16) NOT NULL,
  `legal_region_code` VARCHAR(10) NOT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(6) NOT NULL,
  PRIMARY KEY (`trip_id`, `legal_region_code`),
  CONSTRAINT `trip_regions_legal_region_code_length_check` CHECK ((char_length((legal_region_code)) = 10)),
  KEY `trip_regions_legal_region_code_idx` (`legal_region_code`)
) ENGINE = InnoDB;

CREATE TABLE `trip`.`trips` (
  `id` BINARY(16) NOT NULL,
  `owner_user_id` BINARY(16) NOT NULL,
  `title` VARCHAR(160) NOT NULL,
  `display_destination` VARCHAR(160) NULL,
  `status` VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  `itinerary_version` BIGINT NOT NULL DEFAULT 0,
  `retripped_from_post_id` BINARY(16) NULL,
  `retripped_from_snapshot_version` INT NULL,
  `created_at` DATETIME(6) NOT NULL,
  `updated_at` DATETIME(6) NOT NULL,
  `deleted_at` DATETIME(6) NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `trip_trips_itinerary_version_check` CHECK ((itinerary_version >= 0)),
  CONSTRAINT `trip_trips_status_check` CHECK (((status) IN ('ACTIVE', 'ARCHIVED', 'DELETED'))),
  KEY `trip_trips_created_at_idx` (`created_at`),
  KEY `trip_trips_owner_user_id_idx` (`owner_user_id`),
  KEY `trip_trips_retripped_from_post_id_idx` (`retripped_from_post_id`),
  KEY `trip_trips_status_idx` (`status`)
) ENGINE = InnoDB;

CREATE DATABASE IF NOT EXISTS `voting` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_bin;

CREATE TABLE `voting`.`vote_session_candidates` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `vote_session_id` BINARY(16) NOT NULL,
  `sort_order` INT NOT NULL,
  `place_provider` VARCHAR(40) NOT NULL,
  `external_place_id` VARCHAR(120) NOT NULL,
  `place_name` VARCHAR(240) NOT NULL,
  `address` TEXT NULL,
  `lat` DECIMAL(10,7) NULL,
  `lng` DECIMAL(10,7) NULL,
  `thumbnail_url` TEXT NULL,
  `category` VARCHAR(80) NULL,
  `sticker_count` INT NOT NULL DEFAULT 0,
  `selected` BOOLEAN NOT NULL DEFAULT false,
  `selected_rank` INT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `vote_session_candidates_sticker_count_check` CHECK ((sticker_count >= 0)),
  UNIQUE KEY `uq_vote_session_candidates_place` (`vote_session_id`, `place_provider`, `external_place_id`),
  UNIQUE KEY `uq_vote_session_candidates_sort_order` (`vote_session_id`, `sort_order`)
) ENGINE = InnoDB;

CREATE TABLE `voting`.`vote_session_itinerary_links` (
  `vote_session_id` BINARY(16) NOT NULL,
  `candidate_id` BINARY(16) NOT NULL,
  `itinerary_item_id` BINARY(16) NULL,
  `outcome` VARCHAR(30) NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`vote_session_id`, `candidate_id`),
  CONSTRAINT `vote_session_itinerary_links_outcome_check` CHECK (((outcome) IN ('ADDED', 'SKIPPED_DUPLICATE'))),
  KEY `idx_vote_session_itinerary_links_item` (`itinerary_item_id`)
) ENGINE = InnoDB;

CREATE TABLE `voting`.`vote_session_participants` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `vote_session_id` BINARY(16) NOT NULL,
  `user_id` BINARY(16) NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
  `sticker_allowance` INT NOT NULL,
  `used_sticker_count` INT NOT NULL DEFAULT 0,
  `submitted_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `vote_session_participants_status_check` CHECK (((status) IN ('NOT_STARTED', 'IN_PROGRESS', 'SUBMITTED'))),
  CONSTRAINT `vote_session_participants_used_sticker_check` CHECK (((used_sticker_count >= 0) AND (used_sticker_count <= sticker_allowance))),
  KEY `idx_vote_session_participants_status` (`vote_session_id`, `status`),
  KEY `idx_vote_session_participants_user` (`user_id`),
  UNIQUE KEY `uq_vote_session_participants_user` (`vote_session_id`, `user_id`)
) ENGINE = InnoDB;

CREATE TABLE `voting`.`vote_session_regions` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `vote_session_id` BINARY(16) NOT NULL,
  `legal_region_code` VARCHAR(10) NOT NULL,
  `region_name` VARCHAR(200) NOT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  UNIQUE KEY `vote_session_regions_session_code_unique` (`vote_session_id`, `legal_region_code`),
  CONSTRAINT `vote_session_regions_code_length_check` CHECK ((char_length((legal_region_code)) = 10)),
  KEY `vote_session_regions_session_order_idx` (`vote_session_id`, `sort_order`)
) ENGINE = InnoDB;

CREATE TABLE `voting`.`vote_sessions` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `trip_id` BINARY(16) NOT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'OPEN',
  `created_by_user_id` BINARY(16) NOT NULL,
  `sticker_allowance` INT NOT NULL,
  `selection_count` INT NOT NULL,
  `candidate_count` INT NOT NULL,
  `opened_at` DATETIME(6) NULL,
  `completed_at` DATETIME(6) NULL,
  `completion_reason` VARCHAR(30) NULL,
  `completed_by_user_id` BINARY(16) NULL,
  `result_applied_at` DATETIME(6) NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `vote_sessions_allowance_within_candidates_check` CHECK ((sticker_allowance <= candidate_count)),
  CONSTRAINT `vote_sessions_candidate_count_check` CHECK ((candidate_count >= 1)),
  CONSTRAINT `vote_sessions_completion_reason_check` CHECK (((completion_reason IS NULL) OR ((completion_reason) IN ('ALL_SUBMITTED', 'OWNER_EARLY_CLOSE')))),
  CONSTRAINT `vote_sessions_selection_count_check` CHECK ((selection_count >= 1)),
  CONSTRAINT `vote_sessions_selection_within_candidates_check` CHECK ((selection_count <= candidate_count)),
  CONSTRAINT `vote_sessions_status_check` CHECK (((status) IN ('DRAFT', 'OPEN', 'COMPLETED'))),
  CONSTRAINT `vote_sessions_sticker_allowance_check` CHECK ((sticker_allowance >= 1)),
  KEY `idx_vote_sessions_status` (`status`),
  KEY `idx_vote_sessions_trip_created` (`trip_id`, `created_at` DESC),
  UNIQUE KEY `uq_vote_sessions_trip_active` ((CASE WHEN ((status) IN ('DRAFT', 'OPEN')) THEN trip_id END))
) ENGINE = InnoDB;

CREATE TABLE `voting`.`vote_stickers` (
  `id` BINARY(16) NOT NULL DEFAULT (UUID_TO_BIN(UUID())),
  `vote_session_id` BINARY(16) NOT NULL,
  `participant_id` BINARY(16) NOT NULL,
  `candidate_id` BINARY(16) NOT NULL,
  `sticker_count` INT NOT NULL,
  `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`id`),
  CONSTRAINT `vote_stickers_count_check` CHECK ((sticker_count >= 1)),
  KEY `idx_vote_stickers_session_candidate` (`vote_session_id`, `candidate_id`),
  UNIQUE KEY `uq_vote_stickers_participant_candidate` (`participant_id`, `candidate_id`)
) ENGINE = InnoDB;
