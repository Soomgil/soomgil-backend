package com.soomgil.trip.api.dto;

import com.soomgil.trip.application.query.dto.TripInviteAvailability;
import java.time.LocalDate;
import java.util.UUID;

/**
 * 로그인 전에도 볼 수 있는 초대 미리보기 응답.
 *
 * @param availability 참여 가능 여부
 * @param tripId 이미 참여 중일 때만 제공하는 여행방 ID
 * @param tripTitle 여행 이름. 사용할 수 없는 초대면 null
 * @param displayDestination 목적지
 * @param startDate 시작일
 * @param endDate 종료일
 * @param inviterName 초대한 사람
 * @param inviterProfileImageUrl 초대한 사람의 프로필 사진
 * @param memberCount 현재 참여 인원
 */
public record TripInvitePreview(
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
