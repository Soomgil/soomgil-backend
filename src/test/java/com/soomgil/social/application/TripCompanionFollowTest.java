package com.soomgil.social.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.soomgil.social.application.port.SocialFollowRepository;
import com.soomgil.social.application.port.SocialNotificationPublisher;
import com.soomgil.social.domain.model.SocialFollowRecord;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TripCompanionFollowTest {

	private static final Instant NOW = Instant.parse("2026-06-20T12:00:00Z");
	private static final UUID NEW = UUID.randomUUID();
	private static final UUID OWNER = UUID.randomUUID();
	private static final UUID FRIEND = UUID.randomUUID();
	private final SocialFollowRepository repository = mock(SocialFollowRepository.class);
	private final SocialNotificationPublisher notifications = mock(SocialNotificationPublisher.class);
	private final SocialFollowService service = new SocialFollowService(repository, () -> NOW, notifications);

	@BeforeEach
	void publicProfiles() {
		when(repository.findProfileVisibility(any())).thenReturn("PUBLIC");
	}

	@Test
	void newMemberAndExistingMembersFollowEachOther() {
		service.connect(NEW, List.of(OWNER, FRIEND));

		for (UUID member : List.of(OWNER, FRIEND)) {
			verify(repository).upsert(NEW, member, "ACTIVE", NOW);
			verify(repository).upsert(member, NEW, "ACTIVE", NOW);
			verify(notifications).publishFollowed(NEW, member, false, NOW);
		}
		// 참여 화면에서 안내받은 본인에게는 멤버 수만큼 알림을 쌓지 않는다.
		verifyNoMoreInteractions(notifications);
	}

	@Test
	void privateProfileReceivesRequestInsteadOfAutomaticFollow() {
		when(repository.findProfileVisibility(NEW)).thenReturn("PRIVATE");

		service.connect(NEW, List.of(OWNER));

		verify(repository).upsert(NEW, OWNER, "ACTIVE", NOW);
		verify(repository).upsert(OWNER, NEW, "PENDING", NOW);
		verify(notifications).publishFollowed(OWNER, NEW, true, NOW);
	}

	@Test
	void doesNotReconnectPairThatUnfollowedInEitherDirection() {
		when(repository.find(OWNER, NEW)).thenReturn(follow(OWNER, NEW, "DELETED", NOW));

		service.connect(NEW, List.of(OWNER));

		verify(repository, never()).upsert(any(), any(), any(), any());
		verifyNoMoreInteractions(notifications);
	}

	@Test
	void keepsExistingFollowAndFillsOnlyMissingDirection() {
		when(repository.find(NEW, OWNER)).thenReturn(follow(NEW, OWNER, "ACTIVE", null));

		service.connect(NEW, List.of(OWNER));

		verify(repository, never()).upsert(eq(NEW), eq(OWNER), any(), any());
		verify(repository).upsert(OWNER, NEW, "ACTIVE", NOW);
		verifyNoMoreInteractions(notifications);
	}

	@Test
	void ignoresSelfAndMissingProfiles() {
		when(repository.findProfileVisibility(FRIEND)).thenReturn(null);

		service.connect(NEW, List.of(NEW, FRIEND));

		verify(repository, never()).upsert(any(), any(), any(), any());
	}

	private SocialFollowRecord follow(UUID follower, UUID following, String status, Instant deletedAt) {
		return new SocialFollowRecord(follower, following, status, NOW, NOW, deletedAt);
	}
}
