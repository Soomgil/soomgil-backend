package com.soomgil.trip.application.command.handler;

import com.soomgil.trip.application.query.handler.TripAccessGuard;
import com.soomgil.trip.application.service.TripInvitationService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.soomgil.common.time.TimeProvider;
import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.trip.application.command.dto.RevokeTripInviteCommand;
import com.soomgil.trip.application.port.TripAccessSnapshot;
import com.soomgil.trip.application.port.TripCommandRepository;
import com.soomgil.trip.application.port.TripInviteReadModel;
import com.soomgil.trip.application.port.TripQueryRepository;
import com.soomgil.trip.application.port.TripSettingsUpdate;
import com.soomgil.trip.domain.model.InviteStatus;
import com.soomgil.trip.domain.model.Trip;
import com.soomgil.trip.domain.model.TripAccessRole;
import com.soomgil.trip.domain.model.TripInvite;
import com.soomgil.trip.domain.model.TripMember;
import com.soomgil.trip.domain.model.TripMemberStatus;
import com.soomgil.trip.domain.model.TripStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TripInvitationRevokeServiceTest {

	private final UUID tripId = UUID.randomUUID();
	private final UUID inviteId = UUID.randomUUID();
	private final UUID ownerUserId = UUID.randomUUID();
	private final CapturingTripCommandRepository commandRepository = new CapturingTripCommandRepository();
	private final StubTripQueryRepository queryRepository = new StubTripQueryRepository();
	private final TripInvitationService service = new TripInvitationService(
		new TripAccessGuard(queryRepository),
		queryRepository,
		commandRepository,
		fixedTime()
	);

	@Test
	void ownerCanRevokeInvite() {
		queryRepository.access = Optional.of(new TripAccessSnapshot(
			tripId,
			ownerUserId,
			TripStatus.ACTIVE,
			TripMemberStatus.ACTIVE,
			ownerUserId
		));

		service.revokeInvite(new RevokeTripInviteCommand(tripId, inviteId, ownerUserId));

		assertThat(commandRepository.revokedInviteId).isEqualTo(inviteId);
		assertThat(commandRepository.revokedByUserId).isEqualTo(ownerUserId);
		assertThat(commandRepository.revokedAt).isEqualTo(Instant.parse("2026-06-16T00:00:00Z"));
	}

	@Test
	void nonOwnerCannotRevokeInvite() {
		UUID memberUserId = UUID.randomUUID();
		queryRepository.access = Optional.of(new TripAccessSnapshot(
			tripId,
			memberUserId,
			TripStatus.ACTIVE,
			TripMemberStatus.ACTIVE,
			ownerUserId
		));

		assertThatThrownBy(() -> service.revokeInvite(new RevokeTripInviteCommand(tripId, inviteId, memberUserId)))
			.isInstanceOfSatisfying(BusinessException.class, exception ->
				assertThat(exception.errorCode()).isEqualTo(ErrorCode.FORBIDDEN)
		);
	}

	@Test
	void rejectsInviteAlreadyChangedByConcurrentRequest() {
		queryRepository.access = Optional.of(new TripAccessSnapshot(
			tripId,
			ownerUserId,
			TripStatus.ACTIVE,
			TripMemberStatus.ACTIVE,
			ownerUserId
		));
		commandRepository.revokeResult = false;

		assertThatThrownBy(() -> service.revokeInvite(new RevokeTripInviteCommand(tripId, inviteId, ownerUserId)))
			.isInstanceOfSatisfying(BusinessException.class, exception ->
				assertThat(exception.errorCode()).isEqualTo(ErrorCode.CONFLICT)
			);
	}

	private TimeProvider fixedTime() {
		return () -> Instant.parse("2026-06-16T00:00:00Z");
	}

	private static class CapturingTripCommandRepository implements TripCommandRepository {

		private UUID revokedInviteId;
		private UUID revokedByUserId;
		private Instant revokedAt;
		private boolean revokeResult = true;

		@Override
		public void saveCreatedTrip(Trip trip, TripMember initialMember, List<String> legalRegionCodes) {
		}

		@Override
		public void saveCreatedRetrip(Trip trip, TripMember initialMember, UUID sourcePostId, int snapshotVersion) {
		}

		@Override
		public void saveTripInvite(TripInvite invite) {
		}

		@Override
		public boolean revokeTripInvite(UUID inviteId, UUID revokedByUserId, Instant revokedAt) {
			this.revokedInviteId = inviteId;
			this.revokedByUserId = revokedByUserId;
			this.revokedAt = revokedAt;
			return revokeResult;
		}

		@Override
		public void addTripMember(TripMember member) {
		}

		@Override
		public boolean acceptTripInvite(UUID inviteId, UUID acceptedByUserId, Instant acceptedAt) {
			return true;
		}

		@Override
		public void updateTrip(TripSettingsUpdate update) {
		}

		@Override
		public void replaceTripRegions(UUID tripId, List<String> legalRegionCodes, Instant createdAt) {
		}

		@Override
		public void softDeleteTrip(UUID tripId, Instant deletedAt) {
		}

		@Override
		public void removeTripMember(UUID tripId, UUID userId, UUID removedByUserId, Instant removedAt) {
		}

		@Override
		public void departUserForAccountDeletion(UUID userId, Instant departedAt) {
		}
	}

	private static class StubTripQueryRepository implements TripQueryRepository {

		private Optional<TripAccessSnapshot> access = Optional.empty();

		@Override
		public Optional<TripAccessSnapshot> findTripAccess(UUID tripId, UUID userId) {
			return access;
		}

		@Override
		public Optional<com.soomgil.trip.application.port.TripReadModel> findTrip(UUID tripId) {
			return Optional.empty();
		}

		@Override
		public List<com.soomgil.trip.application.port.TripMemberReadModel> findTripMembers(
			UUID tripId,
			TripMemberStatus status
		) {
			return List.of();
		}

		@Override
		public com.soomgil.trip.application.port.TripSummaryPage findMyTrips(
			UUID userId,
			TripStatus status,
			TripAccessRole role,
			int page,
			int size,
			List<String> sort
		) {
			return new com.soomgil.trip.application.port.TripSummaryPage(List.of(), 0);
		}

		@Override
		public List<TripInviteReadModel> findTripInvites(UUID tripId, InviteStatus status) {
			return List.of();
		}

		@Override
		public Optional<com.soomgil.trip.application.port.TripInviteAcceptReadModel> findTripInviteForAccept(
			String inviteCode
		) {
			return Optional.empty();
		}
	}
}
