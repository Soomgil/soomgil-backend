package com.soomgil.preference.application.command.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.soomgil.TestcontainersConfiguration;
import com.soomgil.preference.application.command.dto.RecalculateTagStatisticsCommand;
import com.soomgil.preference.domain.policy.TagStatisticSource;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RecalculateTagStatisticsCommandHandlerIntegrationTest {

	private static final UUID PARK_ENRICHMENT_ID = UUID.fromString("00000000-0000-0000-0000-000000001301");
	private static final UUID MUSEUM_ENRICHMENT_ID = UUID.fromString("00000000-0000-0000-0000-000000001302");

	@Autowired
	private RecalculateTagStatisticsCommandHandler handler;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@BeforeEach
	void setUp() {
		cleanUp();

		insertEnrichment(PARK_ENRICHMENT_ID, "park-place", "park");
		insertEnrichment(MUSEUM_ENRICHMENT_ID, "museum-place", "museum");

		insertFinalReaction("00000000-0000-0000-0000-000000001311", "park-place", "NOPE", PARK_ENRICHMENT_ID);
		insertFinalReaction("00000000-0000-0000-0000-000000001312", "park-place", "LIKE", PARK_ENRICHMENT_ID);
		insertFinalReaction("00000000-0000-0000-0000-000000001313", "park-place", "SUPER_LIKE", PARK_ENRICHMENT_ID);
		insertFinalReaction("00000000-0000-0000-0000-000000001314", "museum-place", "NOPE", MUSEUM_ENRICHMENT_ID);

		insertHistoricalEvent("00000000-0000-0000-0000-000000001311", "park-place", "LIKE", PARK_ENRICHMENT_ID);
		insertHistoricalEvent("00000000-0000-0000-0000-000000001311", "park-place", "SUPER_LIKE", PARK_ENRICHMENT_ID);
		insertHistoricalEvent("00000000-0000-0000-0000-000000001311", "park-place", "NOPE", PARK_ENRICHMENT_ID);
	}

	@AfterEach
	void tearDown() {
		cleanUp();
	}

	private void cleanUp() {
		jdbcTemplate.update("DELETE FROM preference.tag_statistics");
		jdbcTemplate.update("DELETE FROM preference.tag_statistic_runs");
		jdbcTemplate.update("DELETE FROM preference.user_swipe_events");
		jdbcTemplate.update("DELETE FROM preference.user_place_reactions");
		jdbcTemplate.update("DELETE FROM preference.place_tag_enrichment_tags");
		jdbcTemplate.update("DELETE FROM preference.place_tag_enrichment_candidates");
		jdbcTemplate.update("DELETE FROM preference.place_tag_enrichments");
	}

	@Test
	void calculatesServingStatisticsFromRealSwipeEventsIncludingHistory() {
		assertThatThrownBy(() -> handler.handle(new RecalculateTagStatisticsCommand(
			new BigDecimal("2"),
			TagStatisticSource.REAL_USER,
			null,
			false
		)))
			.isInstanceOf(IllegalStateException.class)
			.hasMessage("Real user statistics have not met the serving transition policy.");

		var result = handler.handle(new RecalculateTagStatisticsCommand(
			new BigDecimal("2"),
			TagStatisticSource.REAL_USER,
			null,
			true
		));

		Map<String, Object> run = jdbcTemplate.queryForMap("""
			SELECT
				source,
				status,
				alpha,
				global_positive_rate,
				total_reaction_count,
				positive_reaction_count,
				is_serving
			FROM preference.tag_statistic_runs
			WHERE id = ?
			""", result.runId());

		assertThat(run)
			.containsEntry("source", "REAL_USER")
			.containsEntry("status", "SUCCEEDED")
			.containsEntry("total_reaction_count", 7L)
			.containsEntry("positive_reaction_count", 4L)
			.containsEntry("is_serving", true);
		assertThat((BigDecimal) run.get("alpha")).isEqualByComparingTo("2");
		assertThat((BigDecimal) run.get("global_positive_rate")).isEqualByComparingTo("0.571429");

		List<Map<String, Object>> statistics = jdbcTemplate.queryForList("""
			SELECT
				tag.code,
				stat.positive_count,
				stat.reaction_count,
				stat.smoothed_positive_rate,
				stat.preference_discrimination
			FROM preference.tag_statistics stat
			JOIN preference.preference_tags tag ON tag.id = stat.tag_id
			WHERE stat.run_id = ?
			ORDER BY tag.code
			""", result.runId());

		assertThat(statistics).hasSize(2);
		assertStatistic(statistics.get(0), "museum", 0L, 1L, "0.380952", "0.333333");
		assertStatistic(statistics.get(1), "park", 4L, 6L, "0.642857", "0.125000");
	}

	@Test
	void initializesAuditableAiOnlyDefaultStatistics() {
		var result = handler.handle(new RecalculateTagStatisticsCommand(
			new BigDecimal("100"),
			TagStatisticSource.AI_ONLY_DEFAULT,
			null,
			false
		));

		Map<String, Object> run = jdbcTemplate.queryForMap("""
			SELECT source, total_reaction_count, positive_reaction_count, is_serving
			FROM preference.tag_statistic_runs
			WHERE id = ?
			""", result.runId());
		Long invalidStatisticCount = jdbcTemplate.queryForObject("""
			SELECT count(*)
			FROM preference.tag_statistics
			WHERE run_id = ?
				AND (
					preference_discrimination != 0.5
					OR smoothed_positive_rate != 0.5
					OR reaction_count != 0
				)
			""", Long.class, result.runId());
		Long activeTagCount = jdbcTemplate.queryForObject("""
			SELECT count(*)
			FROM preference.preference_tags
			WHERE tag_type = 'TAG' AND is_active = true AND is_selectable = true
			""", Long.class);

		assertThat(run)
			.containsEntry("source", "AI_ONLY_DEFAULT")
			.containsEntry("total_reaction_count", 0L)
			.containsEntry("positive_reaction_count", 0L)
			.containsEntry("is_serving", true);
		assertThat(result.statisticCount()).isEqualTo(activeTagCount.intValue());
		assertThat(invalidStatisticCount).isZero();
	}

	private void insertEnrichment(UUID enrichmentId, String externalPlaceId, String tagCode) {
		UUID tagId = jdbcTemplate.queryForObject(
			"SELECT id FROM preference.preference_tags WHERE code = ?",
			UUID.class,
			tagCode
		);
		jdbcTemplate.update("""
			INSERT INTO preference.place_tag_enrichments (
				id, provider, external_place_id, status, selected_count, enriched_at
			)
			VALUES (?, 'KTO', ?, 'SUCCEEDED', 1, NOW(6))
			""", enrichmentId, externalPlaceId);
		jdbcTemplate.update("""
			INSERT INTO preference.place_tag_enrichment_tags (
				enrichment_id, tag_id, confidence, weight, rank_order
			)
			VALUES (?, ?, 0.9000, 0.8000, 1)
			""", enrichmentId, tagId);
	}

	private void insertFinalReaction(
		String userId,
		String externalPlaceId,
		String reaction,
		UUID enrichmentId
	) {
		jdbcTemplate.update("""
			INSERT INTO preference.user_place_reactions (
				id, user_id, provider, external_place_id, reaction, place_tag_enrichment_id
			)
			VALUES (?, ?, 'KTO', ?, ?, ?)
			""", UUID.randomUUID(), UUID.fromString(userId), externalPlaceId, reaction, enrichmentId);
		insertHistoricalEvent(userId, externalPlaceId, reaction, enrichmentId);
	}

	private void insertHistoricalEvent(
		String userId,
		String externalPlaceId,
		String reaction,
		UUID enrichmentId
	) {
		jdbcTemplate.update("""
			INSERT INTO preference.user_swipe_events (
				user_id, provider, external_place_id, reaction, place_tag_enrichment_id
			)
			VALUES (?, 'KTO', ?, ?, ?)
			""", UUID.fromString(userId), externalPlaceId, reaction, enrichmentId);
	}

	private void assertStatistic(
		Map<String, Object> statistic,
		String tagCode,
		long positiveCount,
		long reactionCount,
		String smoothedPositiveRate,
		String discrimination
	) {
		assertThat(statistic)
			.containsEntry("code", tagCode)
			.containsEntry("positive_count", positiveCount)
			.containsEntry("reaction_count", reactionCount);
		assertThat((BigDecimal) statistic.get("smoothed_positive_rate"))
			.isEqualByComparingTo(smoothedPositiveRate);
		assertThat((BigDecimal) statistic.get("preference_discrimination"))
			.isEqualByComparingTo(discrimination);
	}
}
