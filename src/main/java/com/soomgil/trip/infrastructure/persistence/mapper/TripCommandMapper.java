package com.soomgil.trip.infrastructure.persistence.mapper;

import com.soomgil.trip.application.port.TripSettingsUpdate;
import com.soomgil.trip.infrastructure.persistence.row.TripInviteRow;
import com.soomgil.trip.infrastructure.persistence.row.TripMemberRow;
import com.soomgil.trip.infrastructure.persistence.row.TripRegionRow;
import com.soomgil.trip.infrastructure.persistence.row.TripRow;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 여행방 쓰기 SQL mapper.
 *
 * <p>transaction 경계는 command handler가 가진다. mapper는 단일 SQL 실행만 담당한다.
 */
@Mapper
public interface TripCommandMapper {

	/**
	 * 여행방 row를 추가한다.
	 *
	 * @param row 저장할 여행방 row
	 */
	void insertTrip(TripRow row);

	/**
	 * 여행방 멤버십 row를 추가한다.
	 *
	 * @param row 저장할 멤버십 row
	 */
	void insertTripMember(TripMemberRow row);

	/**
	 * 여행방 법정동 code row를 추가한다.
	 *
	 * @param row 저장할 지역 row
	 */
	void insertTripRegion(TripRegionRow row);

	/**
	 * 여행방 초대 row를 추가한다.
	 *
	 * @param row 저장할 초대 row
	 */
	void insertTripInvite(TripInviteRow row);

	/**
	 * 대기 중인 여행방 초대를 취소 상태로 전환한다.
	 *
	 * @param inviteId 초대 ID
	 * @param revokedAt 취소 시각
	 */
	int revokeTripInvite(@Param("inviteId") UUID inviteId, @Param("revokedAt") Instant revokedAt);

	/**
	 * 초대를 수락 상태로 전환한다.
	 *
	 * @param inviteId 초대 ID
	 * @param acceptedByUserId 수락한 사용자 ID
	 * @param acceptedAt 수락 시각
	 */
	int acceptTripInvite(
		@Param("inviteId") UUID inviteId,
		@Param("acceptedByUserId") UUID acceptedByUserId,
		@Param("acceptedAt") Instant acceptedAt
	);

	/**
	 * 여행방 기본 설정을 갱신한다.
	 *
	 * @param update 갱신할 설정 값
	 */
	void updateTrip(TripSettingsUpdate update);

	/**
	 * 여행방 법정동 code row를 모두 삭제한다.
	 *
	 * @param tripId 여행방 ID
	 */
	void deleteTripRegions(@Param("tripId") UUID tripId);

	/**
	 * 여행방을 soft delete 상태로 전환한다.
	 *
	 * @param tripId 여행방 ID
	 * @param deletedAt 삭제 시각
	 */
	void softDeleteTrip(@Param("tripId") UUID tripId, @Param("deletedAt") Instant deletedAt);

	/**
	 * active 멤버를 제거 상태로 전환한다.
	 *
	 * @param tripId 여행방 ID
	 * @param userId 제거할 사용자 ID
	 * @param removedByUserId 제거한 owner 사용자 ID
	 * @param removedAt 제거 시각
	 */
	void removeTripMember(
		@Param("tripId") UUID tripId,
		@Param("userId") UUID userId,
		@Param("removedByUserId") UUID removedByUserId,
		@Param("removedAt") Instant removedAt
	);

	List<UUID> findOwnedTripIdsForAccountDeletion(@Param("userId") UUID userId);

	Optional<UUID> findNextActiveMemberUserId(
		@Param("tripId") UUID tripId,
		@Param("departingUserId") UUID departingUserId
	);

	void transferTripOwnership(
		@Param("tripId") UUID tripId,
		@Param("newOwnerUserId") UUID newOwnerUserId,
		@Param("updatedAt") Instant updatedAt
	);

	/** 활성 멤버십을 탈퇴 처리하고 실제로 변경된 여행방 ID를 반환한다. */
	default List<UUID> leaveAllActiveMemberships(UUID userId, Instant leftAt) {
		List<UUID> tripIds = findActiveMembershipTripIdsForUpdate(userId);
		if (!tripIds.isEmpty()) {
			updateActiveMembershipsToLeft(userId, leftAt);
		}
		return tripIds;
	}

	List<UUID> findActiveMembershipTripIdsForUpdate(@Param("userId") UUID userId);

	int updateActiveMembershipsToLeft(
		@Param("userId") UUID userId,
		@Param("leftAt") Instant leftAt
	);
}
