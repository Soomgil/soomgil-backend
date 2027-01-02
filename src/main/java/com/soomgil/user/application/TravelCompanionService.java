package com.soomgil.user.application;

import com.soomgil.global.cache.InvalidatesMyPageCache;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.user.domain.model.UserException;
import com.soomgil.user.infrastructure.persistence.UserMeMapper;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

	/** 로그인한 본인의 결과만 복원한다. 공개 프로필에는 get만 사용한다. */
	public com.fasterxml.jackson.databind.JsonNode quiz(UUID id) {
		return TravelQuiz.decode(profiles.quiz(id));
	}

	/** 유형 및 상세 결과를 한 행에 함께 저장한다. */
	@InvalidatesMyPageCache({"profile", "social", "stories"})
	public void saveQuiz(UUID id, String code, TravelQuiz.Submission input) {
		requireProfile(profiles.saveQuiz(id, code, TravelQuiz.encode(code, input)));
	}

	/** 재검사 시 기존 유형을 교체한다. */
	public void save(UUID userId, String code) {
		requireProfile(profiles.saveTravelType(userId, code));
	}

	/** 검사 결과를 유지한 채 기본 프로필로 복귀한다. */
	@Transactional
	@InvalidatesMyPageCache({"profile", "social", "stories"})
	public void resetPhoto(UUID userId) {
		requireProfile(profiles.resetPhoto(userId));
	}

	/** 본인이 직접 기록한 시도를 최근 등록 순으로 반환한다. */
	public List<String> footprints(UUID userId) {
		return profiles.footprints(userId);
	}

	/** 같은 지역을 반복 등록해도 스탬프는 하나만 유지한다. */
	public void markVisited(UUID userId, String region, boolean visited) {
		if (visited) {
			profiles.addFootprint(userId, region);
		} else {
			profiles.removeFootprint(userId, region);
		}
	}

	private void requireProfile(int rows) {
		if (rows != 1) {
			throw new UserException(ErrorCode.PROFILE_NOT_FOUND, "Profile not found");
		}
	}
}
