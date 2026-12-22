package com.soomgil.user.application;

import com.soomgil.global.error.ErrorCode;
import com.soomgil.user.domain.model.UserException;
import com.soomgil.user.infrastructure.persistence.UserMeMapper;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** 여행 검사 결과와 직접 등록한 사진을 서로 독립적으로 관리한다. */
@Service
public class TravelCompanionService {
	private final UserMeMapper profiles;

	public TravelCompanionService(UserMeMapper profiles) {
		this.profiles = profiles;
	}

	/** 검사를 완료한 적이 없으면 null을 반환한다. */
	public String get(UUID userId) {
		return profiles.travelType(userId);
	}

	/** 재검사 시 기존 유형을 교체한다. */
	public void save(UUID userId, String code) {
		requireProfile(profiles.saveTravelType(userId, code));
	}

	/** 검사 결과를 유지한 채 기본 프로필로 복귀한다. */
	public void resetPhoto(UUID userId) {
		requireProfile(profiles.resetPhoto(userId));
	}

	private void requireProfile(int rows) {
		if (rows != 1) {
			throw new UserException(ErrorCode.PROFILE_NOT_FOUND, "Profile not found");
		}
	}
}
