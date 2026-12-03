package com.soomgil.trip.application.command.dto;

import java.util.UUID;

/**
 * 여행방 멤버 제거를 요청하는 command.
 */
public record RemoveTripMemberCommand(
	UUID tripId,
	UUID targetUserId,
	UUID actorUserId
) {
}
