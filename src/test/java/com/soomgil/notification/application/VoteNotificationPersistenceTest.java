package com.soomgil.notification.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.soomgil.TestcontainersConfiguration;
import com.soomgil.notification.infrastructure.persistence.NotificationMapper;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** 실제 MySQL에서 알림 수신 범위와 세션별 중복 방지를 확인한다. */
@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class VoteNotificationPersistenceTest {

	@Autowired
	private NotificationMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void storesOnlyActiveParticipantsAndDeduplicatesEachEvent() {
		UUID trip = UUID.randomUUID();
		UUID session = UUID.randomUUID();
		UUID owner = UUID.randomUUID();
		UUID[] users = {owner, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
		for (UUID user : users) {
			jdbc.update("INSERT INTO auth.users(id) VALUES (?)", user);
		}
		jdbc.update("INSERT INTO trip.trips(id, owner_user_id, title, status, created_at, updated_at) VALUES (?, ?, '부산 여행', 'ACTIVE', NOW(6), NOW(6))", trip, owner);
		jdbc.update("""
			INSERT INTO voting.vote_sessions(id, trip_id, created_by_user_id, status, sticker_allowance, selection_count, candidate_count)
			VALUES (?, ?, ?, 'OPEN', 1, 1, 1)
			""", session, trip, owner);
		for (int i = 0; i < users.length; i++) {
			jdbc.update("INSERT INTO trip.trip_members(id, trip_id, user_id, role, status, joined_at) VALUES (?, ?, ?, 'MEMBER', ?, NOW(6))",
				UUID.randomUUID(), trip, users[i], i == 2 ? "LEFT" : "ACTIVE");
			if (i < 3) {
				jdbc.update("INSERT INTO voting.vote_session_participants(vote_session_id, user_id, sticker_allowance) VALUES (?, ?, 1)", session, users[i]);
			}
		}

		assertThat(send(trip, session, "VOTE_STARTED")).isEqualTo(2);
		assertThat(send(trip, session, "VOTE_STARTED")).isZero();
		assertThat(send(trip, session, "VOTE_COMPLETED")).isEqualTo(2);
		assertThat(send(trip, session, "VOTE_COMPLETED")).isZero();

		assertThat(jdbc.queryForList("SELECT DISTINCT recipient_user_id FROM notification.notifications WHERE trip_id = ?", UUID.class, trip))
			.containsExactlyInAnyOrder(users[0], users[1]);
		assertThat(jdbc.queryForList("SELECT payload->>'$.route' FROM notification.notifications WHERE trip_id = ?", String.class, trip))
			.hasSize(4)
			.allMatch(route -> route.equals("/trips/" + trip + "/route?vote=1&voteSession=" + session));
	}

	private int send(UUID trip, UUID session, String type) {
		return mapper.insertVoteNotifications(trip, session, type, "투표 알림", Instant.now());
	}
}
