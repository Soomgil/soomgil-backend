package com.soomgil.trip.application.service;

import com.soomgil.common.cqrs.NoResult;
import com.soomgil.common.time.TimeProvider;
import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.trip.application.command.dto.RevokeTripInviteCommand;
import com.soomgil.trip.application.port.TripCommandRepository;
import com.soomgil.trip.application.port.TripQueryRepository;
import com.soomgil.trip.application.query.dto.ListTripInvitesQuery;
import com.soomgil.trip.application.query.dto.TripInviteView;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import java.util.List;
import java.util.Objects;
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
	 * {@link RevokeTripInviteCommand}를 처리해 초대를 취소한다.
	 *
	 * <p>owner 권한을 확인한 뒤 PENDING 초대를 REVOKED로 전환한다.
	 */
	@Transactional
	public NoResult revokeInvite(RevokeTripInviteCommand command) {
		accessGuard.requireOwner(command.tripId(), command.actorUserId());
		if (!commandRepository.revokeTripInvite(command.inviteId(), command.actorUserId(), timeProvider.now())) {
			throw new BusinessException(ErrorCode.CONFLICT, "Trip invite is no longer pending.");
		}
		return NoResult.INSTANCE;
	}
}
