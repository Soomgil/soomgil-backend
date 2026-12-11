package com.soomgil.trip.application.port;

import java.util.UUID;

/** 여행방 presence 토픽에 커서를 발행할 수 있는 활성 멤버인지 확인한다. */
public interface TripCursorAccess {

	/**
	 * 인증된 사용자의 커서 발행 권한을 확인한다.
	 *
	 * @throws com.soomgil.global.error.BusinessException 여행방이 없거나 활성 멤버가 아닌 경우
	 */
	void requireActiveMember(UUID tripId, UUID userId);
}
