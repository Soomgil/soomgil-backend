package com.soomgil.preference.domain.policy;

import java.util.Optional;
import java.util.Set;

/**
 * 취향 평가 카드를 골고루 섞을 때 사용하는 장소 종류.
 *
 * <p>추천 점수 계산에는 쓰지 않는다. 점수는 항상 장소의 확정 태그로 계산한다.
 */
public enum SwipePlaceKind {
	NATURE("nature_scene"),
	HISTORY_CULTURE("history_culture"),
	ACTIVITY("activity"),
	CITY("space_context");

	private static final int SHOPPING = 38;
	private static final String LOCAL_MARKET_TAG = "local_culture";
	/** 여행코스, 숙박, 음식점. 주변 풍경 태그가 붙어 있어도 장소 자체의 취향을 묻기 어렵다. */
	private static final Set<Integer> EXCLUDED_CONTENT_TYPES = Set.of(25, 32, 39);

	private final String tagGroup;

	SwipePlaceKind(String tagGroup) {
		this.tagGroup = tagGroup;
	}

	/**
	 * 관광 콘텐츠 유형과 대표 태그로 장소 종류를 정한다.
	 *
	 * @param contentTypeId KTO 콘텐츠 유형 번호. 원천에 없는 장소면 null
	 * @param leadTagCode 분위기를 제외하고 순위가 가장 높은 확정 태그. 태그가 없으면 null
	 * @param leadTagGroup 대표 태그의 상위 그룹. 태그가 없으면 null
	 * @return 장소 종류. 평가해도 취향을 알기 어려운 장소면 빈 값
	 */
	public static Optional<SwipePlaceKind> of(Integer contentTypeId, String leadTagCode, String leadTagGroup) {
		if (contentTypeId != null && (EXCLUDED_CONTENT_TYPES.contains(contentTypeId)
			|| contentTypeId == SHOPPING && !LOCAL_MARKET_TAG.equals(leadTagCode))) {
			return Optional.empty();
		}
		for (SwipePlaceKind kind : values()) {
			if (kind.tagGroup.equals(leadTagGroup)) {
				return Optional.of(kind);
			}
		}
		return Optional.empty();
	}
}
