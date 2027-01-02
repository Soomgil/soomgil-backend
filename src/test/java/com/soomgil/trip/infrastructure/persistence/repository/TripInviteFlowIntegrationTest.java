package com.soomgil.trip.infrastructure.persistence.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.soomgil.TestcontainersConfiguration;
import com.soomgil.trip.application.command.dto.AcceptTripInviteCommand;
import com.soomgil.trip.application.command.handler.AcceptTripInviteHandler;
import com.soomgil.trip.application.query.dto.TripInviteAvailability;
import com.soomgil.trip.application.service.TripInvitationService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** 초대 링크 하나로 여러 명이 참여하고 서로 팔로우되는 흐름을 실제 DB에서 확인한다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class TripInviteFlowIntegrationTest {

	private final UUID tripId = UUID.randomUUID();
	private final UUID owner = UUID.randomUUID();
	private final UUID friend = UUID.randomUUID();
	private final UUID privateFriend = UUID.randomUUID();

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private AcceptTripInviteHandler accept;

	@Autowired
	private TripInvitationService invitations;

	@Test
	void severalFriendsJoinWithOneLinkAndFollowEachOther() {
		insertUser(owner, "방장", "PUBLIC");
		insertUser(friend, "친구", "PUBLIC");
		insertUser(privateFriend, "비공개", "PRIVATE");
		jdbc.update("INSERT INTO trip.trips (id, owner_user_id, title, status, itinerary_version, created_at, updated_at) "
			+ "VALUES (?, ?, '부산 여행', 'ACTIVE', 0, now(), now())", tripId, owner);
		jdbc.update("INSERT INTO trip.trip_members (id, trip_id, user_id, role, status, joined_at) "
			+ "VALUES (?, ?, ?, 'MEMBER', 'ACTIVE', now())", UUID.randomUUID(), tripId, owner);
		jdbc.update("INSERT INTO trip.trip_invites "
			+ "(id, trip_id, created_by_user_id, invite_code, invite_token_hash, status, expires_at, created_at) "
			+ "VALUES (?, ?, ?, 'FLOW1234', 'flow-hash', 'PENDING', now() + interval '7 days', now())",
			UUID.randomUUID(), tripId, owner);

		var preview = invitations.previewInvite("FLOW1234", null);
		assertThat(preview.availability()).isEqualTo(TripInviteAvailability.AVAILABLE);
		assertThat(preview.tripTitle()).isEqualTo("부산 여행");
		assertThat(preview.inviterName()).isEqualTo("방장");
		assertThat(preview.memberCount()).isEqualTo(1);

		accept.handle(new AcceptTripInviteCommand("FLOW1234", friend));
		accept.handle(new AcceptTripInviteCommand("FLOW1234", privateFriend));

		assertThat(jdbc.queryForObject(
			"SELECT count(*) FROM trip.trip_members WHERE trip_id = ? AND status = 'ACTIVE'", Integer.class, tripId
		)).isEqualTo(3);
		assertThat(invitations.previewInvite("FLOW1234", friend).availability())
			.isEqualTo(TripInviteAvailability.ALREADY_MEMBER);
		assertThat(followStatus(friend, owner)).isEqualTo("ACTIVE");
		assertThat(followStatus(owner, friend)).isEqualTo("ACTIVE");
		assertThat(followStatus(privateFriend, friend)).isEqualTo("ACTIVE");
		assertThat(followStatus(friend, privateFriend)).isEqualTo("PENDING");
		assertThat(followStatus(owner, privateFriend)).isEqualTo("PENDING");
	}

	private String followStatus(UUID follower, UUID following) {
		return jdbc.queryForObject(
			"SELECT status FROM social.user_follows WHERE follower_user_id = ? AND following_user_id = ?",
			String.class, follower, following);
	}

	private void insertUser(UUID userId, String name, String visibility) {
		jdbc.update("INSERT INTO auth.users (id) VALUES (?)", userId);
		jdbc.update("INSERT INTO auth.user_profiles (user_id, display_name, profile_visibility) VALUES (?, ?, ?)",
			userId, name, visibility);
	}
}
