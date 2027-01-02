package com.soomgil.preference.domain.policy;

import static org.assertj.core.api.Assertions.assertThat;

import com.soomgil.preference.domain.policy.SwipeFeedMixer.Card;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SwipeFeedMixerTest {

	private final SwipeFeedMixer mixer = new SwipeFeedMixer();

	@Test
	void mixesEveryKindEvenWhenOneKindFillsTheRegion() {
		List<Card> pool = new ArrayList<>();
		pool.addAll(cards("temple", SwipePlaceKind.HISTORY_CULTURE, 30));
		pool.addAll(cards("coast", SwipePlaceKind.NATURE, 5));
		pool.addAll(cards("camping", SwipePlaceKind.ACTIVITY, 5));
		pool.addAll(cards("landmark", SwipePlaceKind.CITY, 5));

		Map<SwipePlaceKind, Long> counts = countKinds(mixer.select(pool, Map.of(), 10), pool);

		assertThat(counts).hasSize(4).allSatisfy((kind, count) -> assertThat(count).isBetween(2L, 3L));
	}

	@Test
	void spreadsLeadTagsInsideTheSameKind() {
		List<Card> pool = new ArrayList<>(cards("temple", SwipePlaceKind.HISTORY_CULTURE, 10));
		pool.addAll(cards("museum", SwipePlaceKind.HISTORY_CULTURE, 1));
		pool.addAll(cards("palace", SwipePlaceKind.HISTORY_CULTURE, 1));

		assertThat(mixer.select(pool, Map.of(), 3)).containsExactly("temple-0", "museum-0", "palace-0");
	}

	@Test
	void asksAboutLessRatedKindsFirst() {
		List<Card> pool = new ArrayList<>(cards("coast", SwipePlaceKind.NATURE, 5));
		pool.addAll(cards("museum", SwipePlaceKind.HISTORY_CULTURE, 5));

		assertThat(mixer.select(pool, Map.of(SwipePlaceKind.NATURE, 2L), 1)).containsExactly("museum-0");
		// 부족한 종류만 몰아서 묻지는 않는다.
		assertThat(mixer.select(pool, Map.of(SwipePlaceKind.NATURE, 2L), 4))
			.containsExactly("museum-0", "coast-0", "museum-1", "coast-1");
	}

	@Test
	void treatsEveryKindRatedEnoughTheSameSoOneKindNeverTakesOver() {
		List<Card> pool = new ArrayList<>(cards("coast", SwipePlaceKind.NATURE, 2));
		pool.addAll(cards("museum", SwipePlaceKind.HISTORY_CULTURE, 2));

		assertThat(mixer.select(pool, Map.of(
			SwipePlaceKind.NATURE, 40L, SwipePlaceKind.HISTORY_CULTURE, 3L
		), 1)).containsExactly("coast-0");
	}

	@Test
	void usesPlacesWithoutKindOnlyToFillTheRestAndKeepsTheirOrder() {
		List<Card> pool = new ArrayList<>(cards("shop", null, 5));
		pool.addAll(cards("coast", SwipePlaceKind.NATURE, 1));

		assertThat(mixer.select(pool, Map.of(), 3)).containsExactly("coast-0", "shop-0", "shop-1");
		assertThat(mixer.select(cards("shop", null, 2), Map.of(), 10)).containsExactly("shop-0", "shop-1");
	}

	@Test
	void showsPlacesWithPhotosBeforePlacesWithout() {
		List<Card> pool = List.of(
			new Card("no-photo", SwipePlaceKind.NATURE, "coast", false),
			new Card("shop", null, null, true)
		);

		assertThat(mixer.select(pool, Map.of(), 2)).containsExactly("shop", "no-photo");
	}

	@Test
	void classifiesPlacesByLeadTagAndLeavesOutPlacesThatTellLittleAboutTaste() {
		assertThat(SwipePlaceKind.of(12, "coast", "nature_scene")).contains(SwipePlaceKind.NATURE);
		assertThat(SwipePlaceKind.of(14, "museum", "history_culture")).contains(SwipePlaceKind.HISTORY_CULTURE);
		assertThat(SwipePlaceKind.of(28, "camping", "activity")).contains(SwipePlaceKind.ACTIVITY);
		assertThat(SwipePlaceKind.of(null, "landmark", "space_context")).contains(SwipePlaceKind.CITY);
		// 음식점, 숙박, 여행코스는 주변 풍경 태그가 붙어 있어도 장소 취향을 묻기 어렵다.
		for (int type : List.of(25, 32, 39)) {
			assertThat(SwipePlaceKind.of(type, "coast", "nature_scene")).isEmpty();
		}
		// 쇼핑은 지역 시장만 남긴다.
		assertThat(SwipePlaceKind.of(38, "local_culture", "history_culture")).contains(SwipePlaceKind.HISTORY_CULTURE);
		assertThat(SwipePlaceKind.of(38, "urban", "space_context")).isEmpty();
		assertThat(SwipePlaceKind.of(12, "healing", "mood")).isEmpty();
		assertThat(SwipePlaceKind.of(12, null, null)).isEmpty();
	}

	private List<Card> cards(String tag, SwipePlaceKind kind, int count) {
		return IntStream.range(0, count).mapToObj(index -> new Card(tag + "-" + index, kind, tag, true)).toList();
	}

	private Map<SwipePlaceKind, Long> countKinds(List<String> ids, List<Card> pool) {
		assertThat(ids).doesNotHaveDuplicates().hasSize(10);
		return pool.stream().filter(card -> ids.contains(card.externalPlaceId()))
			.collect(Collectors.groupingBy(Card::kind, Collectors.counting()));
	}
}
