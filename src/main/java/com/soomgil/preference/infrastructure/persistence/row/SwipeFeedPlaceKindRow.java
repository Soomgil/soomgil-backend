package com.soomgil.preference.infrastructure.persistence.row;

/**
 * 평가 카드를 종류별로 섞기 위해 읽는 장소의 콘텐츠 유형과 대표 태그 row.
 *
 * @param contentTypeId 관광 원천에 없는 장소면 null
 */
public record SwipeFeedPlaceKindRow(
	String externalPlaceId,
	Integer contentTypeId,
	String leadTagCode,
	String leadTagGroup
) {
}
