package com.soomgil.trip.infrastructure.persistence.row;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** 초대 미리보기 SQL row. */
public record TripInvitePreviewRow(
	UUID tripId,
	String status,
	Instant expiresAt,
	String tripStatus,
	String tripTitle,
	String displayDestination,
	LocalDate startDate,
	LocalDate endDate,
	String inviterName,
	String inviterProfileImageUrl,
	int memberCount
) {
}
