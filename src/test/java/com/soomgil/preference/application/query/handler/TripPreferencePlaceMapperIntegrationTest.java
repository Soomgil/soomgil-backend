package com.soomgil.preference.application.query.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.soomgil.TestcontainersConfiguration;
import com.soomgil.preference.infrastructure.persistence.mapper.TripPreferencePlaceMapper;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** 실제 MyBatis 매핑과 공개 범위, 지도 범위, 긍정 반응 필터를 검증한다. */
@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class TripPreferencePlaceMapperIntegrationTest {

	private static final String INSIDE = "900000001";
	private static final String OUTSIDE = "900000002";

	@Autowired
	private TripPreferencePlaceMapper mapper;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void returnsOnlyAllowedMembersAndPositiveReactionsInViewport() {
		List<String> ids = IntStream.rangeClosed(1, 6)
			.mapToObj(i -> "00000000-0000-0000-0000-9" + String.format("%011d", i)).toList();
		jdbc.update("""
			INSERT INTO tourism_source.attractions(no, content_id, title, addr1, addr2, latitude, longitude)
			VALUES (900000001, 900000001, 'Inside', 'A', 'B', 33.5, 126.5), (900000002, 900000002, 'Outside', NULL, NULL, 38, 128)
			""");
		for (int i = 1; i <= 6; i++) {
			UUID id = UUID.fromString(ids.get(i - 1));
			jdbc.update("INSERT INTO auth.users(id) VALUES (?)", id);
			jdbc.update("INSERT INTO auth.user_profiles(user_id, display_name, profile_visibility) VALUES (?, ?, ?)",
				id, "Member " + i, List.of(1, 3, 4, 5).contains(i) ? "PRIVATE" : "PUBLIC");
			react(id, INSIDE, i == 6 ? "NOPE" : "LIKE");
			react(id, OUTSIDE, "SUPER_LIKE");
		}
		follow(ids.get(0), ids.get(3), "ACTIVE");
		follow(ids.get(0), ids.get(4), "PENDING");

		var result = mapper.find(ids.get(0), ids, 126, 33, 127, 34);

		assertEquals(List.of(ids.get(0), ids.get(1), ids.get(3)), result.stream().map(row -> row.userId()).toList());
		assertTrue(result.stream().allMatch(row -> row.name().equals("Inside") && row.reaction().equals("LIKE")));
		assertEquals(33.5, result.get(0).lat());
		assertEquals(1, mapper.find(ids.get(0), List.of(ids.get(0)), 126, 33, 127, 34).size());
		assertTrue(mapper.find(ids.get(0), ids, 120, 30, 121, 31).isEmpty());
	}

	private void react(UUID userId, String placeId, String reaction) {
		jdbc.update("""
			INSERT INTO preference.user_place_reactions(id, user_id, provider, external_place_id, reaction, last_source)
			VALUES (?, ?, 'KTO', ?, ?, 'HOME_BACKGROUND')
			""", UUID.randomUUID(), userId, placeId, reaction);
	}

	private void follow(String follower, String following, String status) {
		jdbc.update("INSERT INTO social.user_follows(follower_user_id, following_user_id, status) VALUES (?, ?, ?)",
			UUID.fromString(follower), UUID.fromString(following), status);
	}
}
