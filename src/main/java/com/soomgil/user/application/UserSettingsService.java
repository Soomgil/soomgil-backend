package com.soomgil.user.application;

import com.soomgil.global.cache.InvalidatesMyPageCache;
import com.soomgil.global.cache.MyPageCached;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.user.api.dto.UserSettings;
import com.soomgil.user.application.command.UpdateMySettingsCommand;
import com.soomgil.user.application.query.GetMySettingsQuery;
import com.soomgil.user.domain.model.UserException;
import com.soomgil.user.domain.model.UserSettingsRecord;
import com.soomgil.user.domain.policy.UserSettingsPolicy;
import com.soomgil.user.infrastructure.persistence.UserMeSettingsMapper;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 계정의 개인 설정을 조회하고 변경한다. */
@Service
public class UserSettingsService {

	private static final String DEFAULT_LANGUAGE = "ko";
	private static final String DEFAULT_TIMEZONE = "Asia/Seoul";

	private final UserMeSettingsMapper settingsMapper;

	public UserSettingsService(UserMeSettingsMapper settingsMapper) {
		this.settingsMapper = settingsMapper;
	}

	/** 설정이 없으면 기본 설정을 반환한다. */
	@Transactional(readOnly = true)
	@MyPageCached("profile")
	public UserSettings getMySettings(GetMySettingsQuery query) {
		UserSettingsRecord record = settingsMapper.findByUserId(query.userId())
			.orElseGet(() -> defaultSettings(query.userId()));

		return new UserSettings(
			record.displayLanguage(),
			record.timezone(),
			record.marketingEmailOptIn(),
			record.marketingEmailOptedInAt(),
			record.marketingEmailOptedOutAt(),
			record.tripInviteEmailOptIn()
		);
	}

	private UserSettingsRecord defaultSettings(UUID userId) {
		return new UserSettingsRecord(
			userId,
			DEFAULT_LANGUAGE,
			DEFAULT_TIMEZONE,
			false,
			null,
			null,
			true
		);
	}

	/** 부분 변경을 저장하고 커밋 후 프로필 캐시를 무효화한다. */
	@Transactional
	@InvalidatesMyPageCache({"profile"})
	public UserSettings updateMySettings(UpdateMySettingsCommand command) {
		UserSettingsRecord current = settingsMapper.findByUserId(command.userId())
			.orElseThrow(() -> new UserException(ErrorCode.PROFILE_NOT_FOUND,
				"User settings row not found for user: " + command.userId()));

		String displayLanguage = command.displayLanguage() != null
			? command.displayLanguage() : current.displayLanguage();
		String timezone = command.timezone() != null
			? command.timezone() : current.timezone();

		UserSettingsPolicy.validateDisplayLanguage(displayLanguage);
		UserSettingsPolicy.validateTimezone(timezone);

		boolean marketingOptIn = command.marketingEmailOptIn() != null
			? command.marketingEmailOptIn() : current.marketingEmailOptIn();
		boolean tripInviteOptIn = command.tripInviteEmailOptIn() != null
			? command.tripInviteEmailOptIn() : current.tripInviteEmailOptIn();

		OffsetDateTime marketingOptedInAt = current.marketingEmailOptedInAt();
		OffsetDateTime marketingOptedOutAt = current.marketingEmailOptedOutAt();
		OffsetDateTime now = OffsetDateTime.now();

		boolean marketingFlipped = (command.marketingEmailOptIn() != null)
			&& (command.marketingEmailOptIn() != current.marketingEmailOptIn());
		if (marketingFlipped) {
			if (marketingOptIn) {
				marketingOptedInAt = now;
			} else {
				marketingOptedOutAt = now;
			}
		}

		UserSettingsRecord merged = new UserSettingsRecord(
			command.userId(),
			displayLanguage,
			timezone,
			marketingOptIn,
			marketingOptedInAt,
			marketingOptedOutAt,
			tripInviteOptIn
		);

		int updated = settingsMapper.updateRecord(command.userId(), merged);
		if (updated == 0) {
			throw new UserException(ErrorCode.PROFILE_NOT_FOUND,
				"User settings row not found for user: " + command.userId());
		}

		return new UserSettings(
			merged.displayLanguage(),
			merged.timezone(),
			merged.marketingEmailOptIn(),
			merged.marketingEmailOptedInAt(),
			merged.marketingEmailOptedOutAt(),
			merged.tripInviteEmailOptIn()
		);
	}
}
