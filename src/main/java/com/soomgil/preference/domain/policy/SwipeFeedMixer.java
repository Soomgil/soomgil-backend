package com.soomgil.preference.domain.policy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 취향 평가 카드가 한 종류로 쏠리지 않게 후보에서 골라 섞는다.
 *
 * <p>덜 평가한 종류부터 한 장씩 돌아가며 뽑고, 같은 종류 안에서는 대표 태그가 덜 나온 장소를 먼저 뽑는다.
 * 종류를 알 수 없는 장소는 카드가 모자랄 때만 채우며, 사진이 있는 장소가 사진이 없는 장소보다 항상 앞선다.
 * 조건이 같으면 후보의 순서를 그대로 따른다.
 */
public class SwipeFeedMixer {

	/** 이만큼 평가한 종류는 충분히 물어본 것으로 보고 서로 같게 다룬다. 차이가 커도 한 종류만 계속 묻지 않기 위해서다. */
	private static final long ENOUGH_RATINGS = 3;

	/**
	 * 평가 카드 후보.
	 *
	 * @param externalPlaceId 관광 원천의 장소 ID
	 * @param kind 장소 종류. 알 수 없으면 null
	 * @param leadTag 대표 태그 코드. 없으면 null
	 * @param hasPhoto 대표 사진이 있는지 여부
	 */
	public record Card(String externalPlaceId, SwipePlaceKind kind, String leadTag, boolean hasPhoto) {
	}

	/**
	 * 보여 줄 카드를 순서대로 고른다.
	 *
	 * @param pool 중복 없는 후보. 이미 평가해 제외할 장소는 호출자가 미리 뺀다
	 * @param ratedCounts 사용자가 지금까지 평가한 종류별 장소 수
	 * @param limit 최대 카드 수
	 * @return 고른 장소 ID. 후보가 모자라면 limit보다 적다
	 */
	public List<String> select(List<Card> pool, Map<SwipePlaceKind, Long> ratedCounts, int limit) {
		List<String> selected = new ArrayList<>();
		for (boolean hasPhoto : new boolean[] {true, false}) {
			List<Card> cards = pool.stream().filter(card -> card.hasPhoto() == hasPhoto).toList();
			selectMixed(cards, ratedCounts, limit, selected);
			cards.stream().filter(card -> card.kind() == null).map(Card::externalPlaceId)
				.limit(limit - selected.size()).forEach(selected::add);
		}
		return List.copyOf(selected);
	}

	private void selectMixed(
		List<Card> cards, Map<SwipePlaceKind, Long> ratedCounts, int limit, List<String> selected
	) {
		// 후보에 먼저 나온 종류가 동점에서 앞선다. 후보는 seed로 섞여 있어 특정 종류가 늘 앞서지 않는다.
		List<SwipePlaceKind> order = cards.stream().map(Card::kind).filter(kind -> kind != null).distinct()
			.sorted(Comparator.comparingLong(kind -> Math.min(ENOUGH_RATINGS, ratedCounts.getOrDefault(kind, 0L))))
			.toList();
		Map<SwipePlaceKind, List<Card>> remaining = new EnumMap<>(SwipePlaceKind.class);
		for (Card card : cards) {
			if (card.kind() != null) {
				remaining.computeIfAbsent(card.kind(), kind -> new ArrayList<>()).add(card);
			}
		}
		Map<String, Integer> usedTags = new HashMap<>();
		boolean picked = true;
		while (picked && selected.size() < limit) {
			picked = false;
			for (SwipePlaceKind kind : order) {
				List<Card> candidates = remaining.get(kind);
				if (candidates.isEmpty() || selected.size() >= limit) {
					continue;
				}
				Card next = candidates.stream()
					.min(Comparator.comparingInt(card -> usedTags.getOrDefault(card.leadTag(), 0)))
					.orElseThrow();
				candidates.remove(next);
				usedTags.merge(next.leadTag(), 1, Integer::sum);
				selected.add(next.externalPlaceId());
				picked = true;
			}
		}
	}
}
