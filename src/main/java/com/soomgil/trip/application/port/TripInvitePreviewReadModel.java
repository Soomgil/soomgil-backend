package com.soomgil.trip.application.port;

import com.soomgil.trip.domain.model.InviteStatus;
import com.soomgil.trip.domain.model.TripStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** 초대 화면에 보여 줄 여행과 초대한 사람을 함께 읽는 read model. */
public record TripInvitePreviewReadModel(
	UUID tripId,
	InviteStatus status,
	Instant expiresAt,
	TripStatus tripStatus,
	String tripTitle,
	String displayDestination,
	LocalDate startDate,
	LocalDate endDate,
	String inviterName,
	String inviterProfileImageUrl,
	int memberCount
) {
}
