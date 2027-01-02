package com.soomgil.community;

import static org.assertj.core.api.Assertions.assertThat;

import com.soomgil.TestcontainersConfiguration;
import com.soomgil.community.infrastructure.persistence.mapper.CommunityPostMapper;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class CommunitySummaryCountsTest {
	@Autowired CommunityPostMapper mapper;
	@Autowired JdbcTemplate jdbc;

	@Test
	void aggregatesOnlyRequestedPostsAndSeparatesViewerLikes() {
		UUID user = UUID.randomUUID();
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();
		jdbc.update("INSERT INTO auth.users (id) VALUES (?)", user);
		for (UUID id : List.of(first, second)) {
			jdbc.update("INSERT INTO community.posts (id, source_trip_id, source_trip_version, published_by_user_id, title) VALUES (?, ?, 1, ?, 'Test')", id, UUID.randomUUID(), user);
		}
		jdbc.update("INSERT INTO community.post_likes (post_id, user_id) VALUES (?, ?)", first, user);
		var batch = mapper.summaryCounts(List.of(first, second), user);
		assertThat(batch).containsOnlyKeys(first, second);
		assertThat(batch.get(first)).isEqualTo(new CommunityPostMapper.Counts(first, 1, 0, 0, 0, true));
		assertThat(batch.get(second)).isEqualTo(new CommunityPostMapper.Counts(second, 0, 0, 0, 0, false));
		assertThat(mapper.summaryCounts(List.of(first), null).get(first).likedByMe()).isFalse();
	}
}
