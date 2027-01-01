package com.soomgil.user.application;

import com.fasterxml.jackson.databind.JsonNode;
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

	/** 재검사 시 기존 유형을 교체한다. 저장돼 있던 검사 상세 결과는 지운다. */
	public void save(UUID userId, String code) {
		requireProfile(profiles.saveTravelType(userId, code));
	}

	/**
	 * 본인의 검사 상세 결과를 반환한다. MBTI와 답이 들어 있으므로 다른 사용자에게 보여 주지 않는다.
	 *
	 * @param userId 로그인한 사용자 식별자
	 * @return 검사 상세 결과. 미검사이거나 유형만 저장돼 있으면 null
	 */
	public JsonNode quiz(UUID userId) {
		return TravelQuiz.decode(profiles.travelQuiz(userId));
	}

	/**
	 * 답을 검증한 뒤 여행 유형과 검사 상세 결과를 함께 저장한다.
	 *
	 * @param userId 로그인한 사용자 식별자
	 * @param code 최고 점수인 여행 유형
	 * @param input 제출한 답
	 */
	@InvalidatesMyPageCache({"profile", "social", "stories"})
	public void saveQuiz(UUID userId, String code, TravelQuiz.Submission input) {
		requireProfile(profiles.saveTravelQuiz(userId, code, TravelQuiz.encode(code, input)));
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
