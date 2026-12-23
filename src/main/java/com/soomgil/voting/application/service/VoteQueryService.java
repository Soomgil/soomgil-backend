package com.soomgil.voting.application.service;

import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import com.soomgil.voting.api.dto.TripVoteSessionResult;
import com.soomgil.voting.api.dto.TripVoteSessionState;
import com.soomgil.voting.application.port.VoteParticipantRecord;
import com.soomgil.voting.application.port.VoteSessionRecord;
import com.soomgil.voting.application.port.VoteSessionRepository;
import com.soomgil.voting.application.query.dto.FindCurrentVoteSessionQuery;
import com.soomgil.voting.application.query.dto.FindVoteSessionResultQuery;
import com.soomgil.voting.domain.model.VoteNextScreen;
import com.soomgil.voting.domain.policy.VoteSessionPolicy;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 여행 투표 세션과 결과를 조회한다. */
@Service
public class VoteQueryService {

	private final VoteSessionRepository repository;
	private final TripAccessGuard tripAccessGuard;
	private final VoteSessionAssembler assembler;
	private final VoteResultViewFactory resultViewFactory;

	public VoteQueryService(
		VoteSessionRepository repository,
		TripAccessGuard tripAccessGuard,
		VoteSessionAssembler assembler,
		VoteResultViewFactory resultViewFactory
	) {
		this.repository = Objects.requireNonNull(repository, "repository must not be null");
		this.tripAccessGuard = Objects.requireNonNull(tripAccessGuard, "tripAccessGuard must not be null");
		this.assembler = Objects.requireNonNull(assembler, "assembler must not be null");
		this.resultViewFactory = Objects.requireNonNull(resultViewFactory, "resultViewFactory must not be null");
	}

	/**
	 * {@link FindCurrentVoteSessionQuery}를 처리해 여행 방 진입 시 보여줄 화면을 판정한다.
	 *
	 * <p>진행 중인 세션이 있으면 그 세션을, 없으면 가장 최근 세션을 기준으로 판정한다.
	 * 세션이 아예 없거나 요청자가 참여자가 아니면 지도 화면으로 안내한다.
	 */
	@Transactional(readOnly = true)
	public TripVoteSessionState findCurrentSession(FindCurrentVoteSessionQuery query) {
		tripAccessGuard.requireActiveMember(query.tripId(), query.userId());

		Optional<VoteSessionRecord> found = repository.findActiveByTripId(query.tripId())
			.or(() -> repository.findLatestByTripId(query.tripId()));
		if (found.isEmpty()) {
			return new TripVoteSessionState(false, VoteNextScreen.MAP, null, null);
		}

		VoteSessionRecord session = found.get();
		List<VoteParticipantRecord> participants = repository.findParticipants(session.id());
		VoteParticipantRecord participant = repository.findParticipant(session.id(), query.userId()).orElse(null);

		return new TripVoteSessionState(
			true,
			VoteSessionPolicy.nextScreen(session.status(), participant == null ? null : participant.status()),
			assembler.toDetail(
				session, repository.findCandidates(session.id()), participants, repository.findRegions(session.id())
			),
			assembler.toParticipation(
				participant,
				participant == null ? List.of() : repository.findStickersByParticipant(participant.id())
			)
		);
	}

	/**
	 * {@link FindVoteSessionResultQuery}를 처리해 종료된 투표의 결과를 조회한다.
	 *
	 * <p>active member에게만 노출한다. 아직 진행 중인 세션의 결과를 조회하면 중간 집계가 새어 나가므로
	 * {@code VOTE_SESSION_NOT_FOUND}로 응답한다.
	 */
	@Transactional(readOnly = true)
	public TripVoteSessionResult findResult(FindVoteSessionResultQuery query) {
		tripAccessGuard.requireActiveMember(query.tripId(), query.userId());

		VoteSessionRecord session = repository.findById(query.sessionId())
			.filter(record -> record.tripId().equals(query.tripId()))
			.filter(record -> record.completedAt() != null)
			.orElseThrow(() -> new BusinessException(
				ErrorCode.VOTE_SESSION_NOT_FOUND, "Completed vote session was not found."
			));

		return resultViewFactory.create(
			session,
			repository.findCandidates(session.id()),
			repository.findItineraryLinks(session.id()),
			null,
			null
		);
	}
}
