package com.soomgil.trip.application.service;

import com.soomgil.common.time.TimeProvider;
import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.trip.application.command.dto.RevokeTripInviteCommand;
import com.soomgil.trip.application.port.TripCommandRepository;
import com.soomgil.trip.application.port.TripInvitePreviewReadModel;
import com.soomgil.trip.application.port.TripQueryRepository;
import com.soomgil.trip.application.query.dto.ListTripInvitesQuery;
import com.soomgil.trip.application.query.dto.TripInviteAvailability;
import com.soomgil.trip.application.query.dto.TripInvitePreviewView;
import com.soomgil.trip.application.query.dto.TripInviteView;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import com.soomgil.trip.domain.model.InviteStatus;
import com.soomgil.trip.domain.model.TripMemberStatus;
import com.soomgil.trip.domain.model.TripStatus;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 여행 초대를 조회하고 취소한다. */
@Service
public class TripInvitationService {

	private final TripAccessGuard accessGuard;
	private final TripQueryRepository repository;
	private final TripCommandRepository commandRepository;
	private final TimeProvider timeProvider;

	public TripInvitationService(
		TripAccessGuard accessGuard,
		TripQueryRepository repository,
		TripCommandRepository commandRepository,
		TimeProvider timeProvider
	) {
		this.accessGuard = Objects.requireNonNull(accessGuard, "accessGuard must not be null");
		this.repository = Objects.requireNonNull(repository, "repository must not be null");
		this.commandRepository = Objects.requireNonNull(commandRepository, "commandRepository must not be null");
		this.timeProvider = Objects.requireNonNull(timeProvider, "timeProvider must not be null");
	}

	/**
	 * {@link ListTripInvitesQuery}를 처리해 여행방 초대 목록을 조회한다.
	 *
	 * <p>초대 code는 owner에게만 노출한다.
	 */
	@Transactional(readOnly = true)
	public List<TripInviteView> listInvites(ListTripInvitesQuery query) {
		accessGuard.requireOwner(query.tripId(), query.actorUserId());
		return repository.findTripInvites(query.tripId(), query.status())
			.stream()
			.map(invite -> new TripInviteView(
				invite.id(),
				invite.tripId(),
				invite.inviteCode(),
				invite.inviteeUserId(),
				invite.status(),
				invite.expiresAt(),
				invite.createdAt()
			))
			.toList();
	}

	/**
	 * 초대 링크를 연 사람에게 여행과 초대한 사람을 보여 준다.
	 *
	 * @param inviteCode 초대 code
	 * @param viewerUserId 로그인한 사용자. 비로그인이면 null
	 * @return 참여 가능 여부와 공개 가능한 여행 정보
	 */
	@Transactional(readOnly = true)
	public TripInvitePreviewView previewInvite(String inviteCode, UUID viewerUserId) {
		TripInvitePreviewReadModel invite = repository.findTripInvitePreview(inviteCode)
			.filter(found -> found.tripStatus() == TripStatus.ACTIVE)
			.orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Trip invite was not found."));
		boolean member = viewerUserId != null && repository.findTripAccess(invite.tripId(), viewerUserId)
			.map(access -> access.memberStatus() == TripMemberStatus.ACTIVE)
			.orElse(false);
		TripInviteAvailability availability = availability(invite, member);
		if (availability == TripInviteAvailability.EXPIRED || availability == TripInviteAvailability.UNAVAILABLE) {
			return new TripInvitePreviewView(availability, null, null, null, null, null, null, null, null);
		}
		return new TripInvitePreviewView(
			availability,
			member ? invite.tripId() : null,
			invite.tripTitle(),
			invite.displayDestination(),
			invite.startDate(),
			invite.endDate(),
			invite.inviterName(),
			invite.inviterProfileImageUrl(),
			invite.memberCount()
		);
	}

	private TripInviteAvailability availability(TripInvitePreviewReadModel invite, boolean member) {
		if (member) {
			return TripInviteAvailability.ALREADY_MEMBER;
		}
		if (invite.status() == InviteStatus.EXPIRED || (invite.status() == InviteStatus.PENDING
			&& invite.expiresAt() != null && !invite.expiresAt().isAfter(timeProvider.now()))) {
			return TripInviteAvailability.EXPIRED;
		}
		return invite.status() == InviteStatus.PENDING
			? TripInviteAvailability.AVAILABLE : TripInviteAvailability.UNAVAILABLE;
	}

	/**
	 * {@link RevokeTripInviteCommand}를 처리해 초대를 취소한다.
	 *
	 * <p>owner 권한을 확인한 뒤 PENDING 초대를 REVOKED로 전환한다.
	 */
	@Transactional
	public void revokeInvite(RevokeTripInviteCommand command) {
		accessGuard.requireOwner(command.tripId(), command.actorUserId());
		if (!commandRepository.revokeTripInvite(command.inviteId(), command.actorUserId(), timeProvider.now())) {
			throw new BusinessException(ErrorCode.CONFLICT, "Trip invite is no longer pending.");
		}
	}
}
