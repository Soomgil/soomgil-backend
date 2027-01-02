package com.soomgil.trip.application.command.handler;

import com.soomgil.common.id.Ids;
import com.soomgil.common.time.TimeProvider;
import com.soomgil.trip.application.command.dto.CreateTripInviteCommand;
import com.soomgil.trip.application.command.dto.CreateTripInviteResult;
import com.soomgil.trip.application.port.TripCommandRepository;
import com.soomgil.trip.application.port.TripInviteCodeGenerator;
import com.soomgil.trip.application.port.TripInviteNotificationPublisher;
import com.soomgil.trip.application.port.TripQueryRepository;
import com.soomgil.trip.application.query.dto.TripAccessView;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import com.soomgil.trip.domain.model.TripInvite;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link CreateTripInviteCommand}를 처리해 여행방 초대를 만든다.
 *
 * <p>초대 생성은 owner 전용 작업이다. invite token 원문은 저장하지 않고 SHA-256 hash만 저장한다.
 */
@Component
public class CreateTripInviteHandler {

	private static final Duration DEFAULT_LINK_LIFETIME = Duration.ofDays(7);

	private final TripCommandRepository commandRepository;
	private final TripAccessGuard accessGuard;
	private final TimeProvider timeProvider;
	private final TripInviteCodeGenerator codeGenerator;
	private final TripInviteNotificationPublisher notificationPublisher;

	public CreateTripInviteHandler(
		TripCommandRepository commandRepository,
		TripQueryRepository queryRepository,
		TimeProvider timeProvider,
		TripInviteCodeGenerator codeGenerator,
		TripInviteNotificationPublisher notificationPublisher
	) {
		this.commandRepository = Objects.requireNonNull(commandRepository, "commandRepository must not be null");
		this.accessGuard = new TripAccessGuard(queryRepository);
		this.timeProvider = Objects.requireNonNull(timeProvider, "timeProvider must not be null");
		this.codeGenerator = Objects.requireNonNull(codeGenerator, "codeGenerator must not be null");
		this.notificationPublisher = Objects.requireNonNull(notificationPublisher, "notificationPublisher must not be null");
	}

	@Transactional
	public CreateTripInviteResult handle(CreateTripInviteCommand command) {
		TripAccessView access = accessGuard.requireOwner(command.tripId(), command.actorUserId());
		Instant now = timeProvider.now();
		String inviteCode = codeGenerator.generate();
		TripInvite invite = TripInvite.createPending(
			Ids.newUuid(),
			command.tripId(),
			command.actorUserId(),
			command.inviteeUserId(),
			inviteCode,
			hashInviteToken(inviteCode),
			expiresAt(command, now),
			now
		);
		commandRepository.saveTripInvite(invite);
		if (invite.inviteeUserId() != null) {
			notificationPublisher.publish(
				invite.id(), invite.tripId(), command.actorUserId(), invite.inviteeUserId(), inviteCode, now
			);
		}
		return new CreateTripInviteResult(
			invite.id(),
			invite.tripId(),
			invite.inviteCode(),
			invite.inviteeUserId(),
			invite.status(),
			invite.expiresAt(),
			invite.createdAt()
		);
	}

	/** 여러 명이 쓰는 링크 초대는 기한을 지정하지 않으면 7일 뒤 만료한다. */
	private Instant expiresAt(CreateTripInviteCommand command, Instant now) {
		if (command.expiresAt() != null || command.inviteeUserId() != null) {
			return command.expiresAt();
		}
		return now.plus(DEFAULT_LINK_LIFETIME);
	}

	private String hashInviteToken(String token) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hashed = digest.digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(hashed);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 digest is not available", exception);
		}
	}
}
