package com.soomgil.preference.application.command.dto;

import com.soomgil.place.api.dto.PlaceProvider;

/**
 * 현재 사용자가 반응 없이 넘긴 장소를 본 장소로 기록하는 command.
 *
 * @param provider 장소 원천 provider
 * @param externalPlaceId provider가 부여한 외부 장소 id
 */
public record RecordPlaceViewCommand(
	PlaceProvider provider,
	String externalPlaceId
) {
}
