package com.soomgil.trip.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.trip.application.port.TripAccessSnapshot;
import com.soomgil.trip.application.port.TripCommandRepository;
import com.soomgil.trip.application.port.TripInvitePreviewReadModel;
import com.soomgil.trip.application.port.TripQueryRepository;
import com.soomgil.trip.application.query.dto.TripInviteAvailability;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import com.soomgil.trip.domain.model.InviteStatus;
import com.soomgil.trip.domain.model.TripMemberStatus;
import com.soomgil.trip.domain.model.TripStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TripInvitePreviewServiceTest {

	private static final Instant NOW = Instant.parse("2026-06-16T00:00:00Z");
	private static final UUID TRIP = UUID.randomUUID();
	private static final UUID OWNER = UUID.randomUUID();
	private final TripQueryRepository repository = mock(TripQueryRepository.class);
	private final TripInvitationService service = new TripInvitationService(
		mock(TripAccessGuard.class), repository, mock(TripCommandRepository.class), () -> NOW
	);

	@Test
	void guestSeesTripAndInviterBeforeLogin() {
		invite(InviteStatus.PENDING, NOW.plusSeconds(60), TripStatus.ACTIVE);

		var preview = service.previewInvite("CODE", null);

		assertThat(preview.availability()).isEqualTo(TripInviteAvailability.AVAILABLE);
		assertThat(preview.tripTitle()).isEqualTo("부산 여행");
		assertThat(preview.inviterName()).isEqualTo("지훈");
		assertThat(preview.memberCount()).isEqualTo(3);
		assertThat(preview.tripId()).as("참여 전에는 여행방 ID를 노출하지 않는다").isNull();
	}

	@Test
	void hidesTripDetailsWhenLinkCannotBeUsed() {
		invite(InviteStatus.PENDING, NOW, TripStatus.ACTIVE);
		var expired = service.previewInvite("CODE", null);
		assertThat(expired.availability()).isEqualTo(TripInviteAvailability.EXPIRED);
		assertThat(expired.tripTitle()).isNull();
		assertThat(expired.inviterName()).isNull();

		invite(InviteStatus.REVOKED, null, TripStatus.ACTIVE);
		var revoked = service.previewInvite("CODE", null);
		assertThat(revoked.availability()).isEqualTo(TripInviteAvailability.UNAVAILABLE);
		assertThat(revoked.tripTitle()).isNull();
	}

	@Test
	void existingMemberCanOpenTripEvenFromExpiredLink() {
		invite(InviteStatus.PENDING, NOW, TripStatus.ACTIVE);
		when(repository.findTripAccess(TRIP, OWNER)).thenReturn(Optional.of(
			new TripAccessSnapshot(TRIP, OWNER, TripStatus.ACTIVE, TripMemberStatus.ACTIVE, OWNER)));

		var preview = service.previewInvite("CODE", OWNER);

		assertThat(preview.availability()).isEqualTo(TripInviteAvailability.ALREADY_MEMBER);
		assertThat(preview.tripId()).isEqualTo(TRIP);
	}

	@Test
	void rejectsUnknownCodeAndDeletedTrip() {
		when(repository.findTripInvitePreview("NONE")).thenReturn(Optional.empty());
		assertThatThrownBy(() -> service.previewInvite("NONE", null))
			.isInstanceOfSatisfying(BusinessException.class, e ->
				assertThat(e.errorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));

		invite(InviteStatus.PENDING, null, TripStatus.DELETED);
		assertThatThrownBy(() -> service.previewInvite("CODE", null))
			.isInstanceOfSatisfying(BusinessException.class, e ->
				assertThat(e.errorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND));
	}

	private void invite(InviteStatus status, Instant expiresAt, TripStatus tripStatus) {
		when(repository.findTripInvitePreview("CODE")).thenReturn(Optional.of(new TripInvitePreviewReadModel(
			TRIP, status, expiresAt, tripStatus, "부산 여행", "부산광역시",
			LocalDate.parse("2026-07-01"), LocalDate.parse("2026-07-03"), "지훈", null, 3
		)));
	}
}
