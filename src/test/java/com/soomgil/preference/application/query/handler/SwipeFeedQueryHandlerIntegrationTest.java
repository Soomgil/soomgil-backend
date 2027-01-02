package com.soomgil.preference.application.query.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.soomgil.TestcontainersConfiguration;
import com.soomgil.global.security.CurrentUser;
import com.soomgil.global.security.CurrentUserProvider;
import com.soomgil.place.api.dto.PlaceProvider;
import com.soomgil.place.api.dto.PlaceRef;
import com.soomgil.place.application.port.TourismPlaceFeedClient;
import com.soomgil.place.application.port.TourismPlaceFeedItem;
import com.soomgil.place.application.port.TourismPlaceFeedRequest;
import com.soomgil.place.application.port.TourismPlaceFeedResult;
import com.soomgil.preference.api.dto.SwipeFeedResponse;
import com.soomgil.preference.api.dto.SwipeReaction;
import com.soomgil.preference.application.command.dto.RecordPlaceViewCommand;
import com.soomgil.preference.application.command.handler.RecordPlaceViewCommandHandler;
import com.soomgil.preference.application.query.dto.SwipeFeedQuery;
import com.soomgil.preference.application.service.SwipeTagEnrichmentQueue;
import com.soomgil.preference.infrastructure.persistence.mapper.PreferenceRecommendationMapper;
import com.soomgil.preference.infrastructure.persistence.mapper.PreferenceSwipeFeedMapper;
import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Import({
	TestcontainersConfiguration.class,
	SwipeFeedQueryHandlerIntegrationTest.CurrentUserTestConfiguration.class
})
@SpringBootTest
class SwipeFeedQueryHandlerIntegrationTest {

	private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000901");

	@Autowired
	private SwipeFeedQueryHandler handler;

	@Autowired
	private RecordPlaceViewCommandHandler viewHandler;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private PreferenceSwipeFeedMapper feedMapper;

	@Autowired
	private PreferenceRecommendationMapper recommendationMapper;

	@MockitoBean
	private TourismPlaceFeedClient placeFeedClient;

	@MockitoBean
	private SwipeTagEnrichmentQueue swipeTagEnrichmentQueue;

	@BeforeEach
	void setUp() {
		createExternalContractFixtures();
		jdbcTemplate.update("DELETE FROM preference.user_saved_places");
		jdbcTemplate.update("DELETE FROM preference.user_swipe_events");
		jdbcTemplate.update("DELETE FROM preference.user_place_reactions");
		jdbcTemplate.update("DELETE FROM preference.user_place_views");
		jdbcTemplate.update("DELETE FROM social.user_follows");
		jdbcTemplate.update("DELETE FROM auth.user_profiles");
		when(placeFeedClient.fetch(any())).thenAnswer(call -> {
			List<String> excluded = call.getArgument(0, TourismPlaceFeedRequest.class).excludedPlaceIds();
			return new TourismPlaceFeedResult(List.of(
				place("126508", "Haeundae Beach"),
				place("777777", "Bulguksa"),
				place("999999", "Seoul Forest")
			).stream().filter(place -> !excluded.contains(place.externalPlaceId())).toList(), "next-seed");
		});
		jdbcTemplate.update("""
			INSERT INTO preference.user_place_reactions (
				id,
				user_id,
				provider,
				external_place_id,
				reaction
			)
			VALUES ('00000000-0000-0000-0000-000000000904', ?, 'KTO', '126508', 'LIKE')
			""",
			USER_ID
		);
	}

	private TourismPlaceFeedItem place(String id, String name) {
		String image = "https://cdn.soomgil.example.com/places/" + id + ".jpg";
		return new TourismPlaceFeedItem(
			id, name, "Korea", 37.0, 127.0, image, "관광지", "description", List.of(image)
		);
	}

	private void createExternalContractFixtures() {
		jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS auth");
		jdbcTemplate.execute("CREATE SCHEMA IF NOT EXISTS social");
		jdbcTemplate.execute("""
			CREATE TABLE IF NOT EXISTS auth.user_profiles (
				user_id uuid PRIMARY KEY,
				display_name varchar(80) NOT NULL,
				profile_image_url text
			)
			""");
		jdbcTemplate.execute("""
			CREATE TABLE IF NOT EXISTS social.user_follows (
				follower_user_id uuid NOT NULL,
				following_user_id uuid NOT NULL,
				status varchar(20) NOT NULL,
				deleted_at timestamp with time zone,
				PRIMARY KEY (follower_user_id, following_user_id)
			)
			""");
	}

	@Test
	void excludesReactedPlacesWhenRequested() {
		SwipeFeedResponse response = handler.handle(new SwipeFeedQuery(null, null, 20, true, null));

		assertThat(placeIds(response)).containsExactly("777777", "999999");
		assertThat(response.items().getFirst().myReaction()).isNull();
		assertThat(response.nextSeed()).isEqualTo("next-seed");
	}

	@Test
	void showsSeenPlacesOnlyAfterEveryUnseenPlace() {
		viewHandler.handle(new RecordPlaceViewCommand(PlaceProvider.KTO, "777777"));
		viewHandler.handle(new RecordPlaceViewCommand(PlaceProvider.KTO, "777777"));

		// 처음 보는 장소가 충분하면 본 장소는 나오지 않는다.
		assertThat(placeIds(handler.handle(new SwipeFeedQuery(null, null, 1, true, null)))).containsExactly("999999");

		// 모자라면 본 장소로 채우고, 더 받을 장소가 없다고 알린다.
		SwipeFeedResponse filled = handler.handle(new SwipeFeedQuery(null, null, 20, true, null));
		assertThat(placeIds(filled)).containsExactly("999999", "777777");
		assertThat(filled.nextSeed()).isNull();
	}

	@Test
	void recordingAViewKeepsReactionsAndOtherMembersUntouched() {
		viewHandler.handle(new RecordPlaceViewCommand(PlaceProvider.KTO, "999999"));
		jdbcTemplate.update("UPDATE preference.user_place_views SET user_id = gen_random_uuid()");

		assertThat(placeIds(handler.handle(new SwipeFeedQuery(null, null, 20, true, null))))
			.containsExactly("777777", "999999");
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM preference.user_place_reactions", Integer.class))
			.isEqualTo(1);
		assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM preference.user_swipe_events", Integer.class))
			.isZero();
	}

	private List<String> placeIds(SwipeFeedResponse response) {
		return response.items().stream().map(item -> item.place().externalPlaceId()).toList();
	}

	@Test
	void includesMyReactionWhenRecentPlacesAreNotExcluded() {
		SwipeFeedResponse response = handler.handle(new SwipeFeedQuery(null, "ATTRACTION", 20, false, null));

		assertThat(response.items()).hasSize(3);
		assertThat(response.items().getFirst().place().externalPlaceId()).isEqualTo("126508");
		assertThat(response.items().getFirst().myReaction()).isEqualTo(SwipeReaction.LIKE);
		assertThat(response.items().getFirst().likedByFollowees()).isEmpty();
	}

	@Test
	void readsTheLeadTagWithoutMoodAndTheContentTypeOfEachTaggedPlace() {
		var kinds = feedMapper.findPlaceKinds(List.of("125406", "999999999"));

		// 전국 태그 seed에서 125406의 1순위 태그는 자연이고, 없는 장소는 빠진다.
		assertThat(kinds).singleElement().satisfies(kind -> {
			assertThat(kind.externalPlaceId()).isEqualTo("125406");
			assertThat(kind.leadTagCode()).isEqualTo("nature");
			assertThat(kind.leadTagGroup()).isEqualTo("nature_scene");
			assertThat(kind.contentTypeId()).isEqualTo(12);
		});
	}

	@Test
	void marksOnlyTagsTheMemberActuallyRated() {
		jdbcTemplate.update("DELETE FROM preference.user_preference_tag_weights WHERE user_id = ?", USER_ID);
		jdbcTemplate.update("""
			INSERT INTO preference.user_preference_tag_weights (user_id, tag_id, positive_evidence, preference_score)
			SELECT CAST(? AS uuid), id, CASE code WHEN 'nature' THEN 1 ELSE 0 END, 0.8
			FROM preference.preference_tags WHERE code IN ('nature', 'mountain')
			""", USER_ID.toString());

		var rows = recommendationMapper.findScoreSources(
			List.of(USER_ID.toString()), List.of(new PlaceRef(PlaceProvider.KTO, "125406"))
		);

		// 근거가 0으로 되돌아간 태그(산)와 평가한 적 없는 태그는 평가한 것으로 보지 않는다.
		assertThat(rows).hasSizeGreaterThan(2);
		assertThat(rows.stream().filter(row -> row.rated()).toList()).hasSize(1);
	}

	@TestConfiguration
	static class CurrentUserTestConfiguration {

		@Bean
		CurrentUserProvider currentUserProvider() {
			return () -> new CurrentUser(USER_ID, "min@example.com");
		}
	}
}
