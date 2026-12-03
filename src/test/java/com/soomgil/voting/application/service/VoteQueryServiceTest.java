package com.soomgil.voting.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.soomgil.global.error.BusinessException;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.trip.application.query.handler.TripAccessGuard;
import com.soomgil.voting.application.port.VoteSessionRecord;
import com.soomgil.voting.application.port.VoteSessionRepository;
import com.soomgil.voting.application.query.dto.FindCurrentVoteSessionQuery;
import com.soomgil.voting.application.query.dto.FindVoteSessionResultQuery;
import com.soomgil.voting.domain.model.VoteNextScreen;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VoteQueryServiceTest {

	private final VoteSessionRepository repository = mock(VoteSessionRepository.class);
	private final TripAccessGuard accessGuard = mock(TripAccessGuard.class);
	private final VoteResultViewFactory resultFactory = mock(VoteResultViewFactory.class);
	private final VoteQueryService service = new VoteQueryService(
		repository, accessGuard, mock(VoteSessionAssembler.class), resultFactory
	);

	@Test
	void returnsMapWhenTripHasNoVoteSession() {
		UUID tripId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();
		when(repository.findActiveByTripId(tripId)).thenReturn(Optional.empty());
		when(repository.findLatestByTripId(tripId)).thenReturn(Optional.empty());

		var state = service.findCurrentSession(new FindCurrentVoteSessionQuery(tripId, userId));

		verify(accessGuard).requireActiveMember(tripId, userId);
		assertThat(state.hasSession()).isFalse();
		assertThat(state.nextScreen()).isEqualTo(VoteNextScreen.MAP);
	}

	@Test
	void doesNotExposeResultsBeforeVoteCompletion() {
		UUID tripId = UUID.randomUUID();
		UUID userId = UUID.randomUUID();
		UUID sessionId = UUID.randomUUID();
		VoteSessionRecord openSession = mock(VoteSessionRecord.class);
		when(openSession.tripId()).thenReturn(tripId);
		when(repository.findById(sessionId)).thenReturn(Optional.of(openSession));

		assertThatThrownBy(() -> service.findResult(new FindVoteSessionResultQuery(tripId, sessionId, userId)))
			.isInstanceOfSatisfying(BusinessException.class, error ->
				assertThat(error.errorCode()).isEqualTo(ErrorCode.VOTE_SESSION_NOT_FOUND));

		verify(accessGuard).requireActiveMember(tripId, userId);
		verifyNoInteractions(resultFactory);
	}
}
