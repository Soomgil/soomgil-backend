package com.soomgil.trip.application.query.dto;

/** 초대 링크를 연 사람이 지금 할 수 있는 일. */
public enum TripInviteAvailability {
	/** 참여할 수 있다. */
	AVAILABLE,
	/** 이미 참여 중이라 바로 열 수 있다. */
	ALREADY_MEMBER,
	/** 유효 기간이 지났다. */
	EXPIRED,
	/** 방장이 껐거나 이미 사용된 개인 초대다. */
	UNAVAILABLE
}
