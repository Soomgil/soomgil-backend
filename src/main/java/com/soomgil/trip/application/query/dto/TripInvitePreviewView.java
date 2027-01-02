package com.soomgil.trip.application.query.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * 로그인 전에도 볼 수 있는 초대 미리보기.
 *
 * <p>사용할 수 없는 초대에는 여행 정보를 담지 않는다. {@code tripId}는 이미 참여 중인 멤버에게만 제공한다.
 */
public record TripInvitePreviewView(
	TripInviteAvailability availability,
	UUID tripId,
	String tripTitle,
	String displayDestination,
	LocalDate startDate,
	LocalDate endDate,
	String inviterName,
	String inviterProfileImageUrl,
	Integer memberCount
) {
}
