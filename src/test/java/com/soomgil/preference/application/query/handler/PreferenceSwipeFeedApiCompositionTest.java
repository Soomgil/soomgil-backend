package com.soomgil.preference.application.query.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import com.soomgil.place.application.service.LegalRegionKtoCodeResolver;
import static org.mockito.Mockito.when;

import com.soomgil.global.security.CurrentUser;
import com.soomgil.global.security.CurrentUserProvider;
import com.soomgil.place.application.port.TourismPlaceFeedClient;
import com.soomgil.place.application.port.TourismPlaceFeedItem;
import com.soomgil.place.application.port.TourismPlaceFeedRequest;
import com.soomgil.place.application.port.TourismPlaceFeedResult;
import com.soomgil.place.application.query.dto.AccessibilityFlag;
import com.soomgil.place.application.query.dto.ParkingType;
import com.soomgil.place.application.query.dto.PlaceAccessibilityInfo;
import com.soomgil.place.application.service.PlaceAccessibilityCacheService;
import com.soomgil.preference.application.query.dto.SwipeFeedQuery;
import com.soomgil.preference.application.service.SwipeTagPreparation;
import com.soomgil.preference.application.service.SwipeTagPreparationService;
import com.soomgil.preference.api.dto.TagPreparationStatus;
import com.soomgil.preference.infrastructure.persistence.mapper.PreferenceSwipeFeedMapper;
import com.soomgil.preference.infrastructure.persistence.row.SwipeFeedPlaceKindRow;
import com.soomgil.preference.infrastructure.persistence.row.SwipeFeedReactionRow;
import com.soomgil.social.application.query.handler.FindFolloweePlaceReactionsQueryHandler;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class PreferenceSwipeFeedApiCompositionTest {

	@Test
	void combinesKtoPlaceDataWithStoredTagsAndReaction() {
		UUID userId = UUID.fromString("00000000-0000-0000-0000-000000001201");
		@SuppressWarnings("unchecked")
		ObjectProvider<CurrentUserProvider> currentUserProvider = mock(ObjectProvider.class);
		TourismPlaceFeedClient placeClient = mock(TourismPlaceFeedClient.class);
		PreferenceSwipeFeedMapper mapper = mock(PreferenceSwipeFeedMapper.class);
		FindFolloweePlaceReactionsQueryHandler followees = mock(FindFolloweePlaceReactionsQueryHandler.class);
		SwipeTagPreparationService tagPreparationService = mock(SwipeTagPreparationService.class);
		PlaceAccessibilityCacheService accessibilityCacheService = mock(PlaceAccessibilityCacheService.class);

		when(currentUserProvider.getIfAvailable())
			.thenReturn(() -> new CurrentUser(userId, "min@example.com"));
		when(placeClient.fetch(org.mockito.ArgumentMatchers.any())).thenReturn(new TourismPlaceFeedResult(
			List.of(new TourismPlaceFeedItem(
				"126508", "해운대해수욕장", "부산 해운대구", 35.1587, 129.1604,
				"https://img.example/main.jpg", "12", "넓은 백사장이 있는 해수욕장",
				List.of("https://img.example/main.jpg", "https://img.example/sub.jpg")
			)),
			"next-seed"
		));
		when(mapper.findReactions(userId.toString(), List.of("126508")))
			.thenReturn(List.of(new SwipeFeedReactionRow("126508", "LIKE")));
		when(tagPreparationService.prepare(org.mockito.ArgumentMatchers.any())).thenReturn(Map.of(
			"126508", new SwipeTagPreparation(List.of("바다·해안", "산책"), TagPreparationStatus.READY)
		));
		when(followees.handle(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
		when(accessibilityCacheService.getMany(org.mockito.ArgumentMatchers.any())).thenReturn(Map.of(
			"KTO:126508", new PlaceAccessibilityInfo(
				"09:00~18:00", null, ParkingType.FREE, Set.of(AccessibilityFlag.WHEELCHAIR)
			)
		));

		var handler = new PreferenceSwipeFeedQueryHandler(
			currentUserProvider, placeClient, mapper, followees, tagPreparationService, accessibilityCacheService, mock(LegalRegionKtoCodeResolver.class)
		);
		var response = handler.handle(new SwipeFeedQuery(null, null, 20, false, "seed"));

		org.mockito.Mockito.verifyNoInteractions(accessibilityCacheService);
		assertThat(response.nextSeed()).isEqualTo("next-seed");
		assertThat(response.items()).singleElement().satisfies(item -> {
			assertThat(item.place().externalPlaceId()).isEqualTo("126508");
			assertThat(item.place().description()).isEqualTo("넓은 백사장이 있는 해수욕장");
			assertThat(item.place().photos()).hasSize(2);
			assertThat(item.place().tags()).containsExactly("바다·해안", "산책");
			assertThat(item.place().accessibility().openingHours()).isNull();
			assertThat(item.place().accessibility().flags()).isEmpty();
			assertThat(item.myReaction().name()).isEqualTo("LIKE");
		});
	}

	@Test
	void picksMixedCardsFromAWiderPoolAndPreparesTagsOnlyForThem() {
		UUID userId = UUID.fromString("00000000-0000-0000-0000-000000001202");
		@SuppressWarnings("unchecked")
		ObjectProvider<CurrentUserProvider> currentUserProvider = mock(ObjectProvider.class);
		TourismPlaceFeedClient placeClient = mock(TourismPlaceFeedClient.class);
		PreferenceSwipeFeedMapper mapper = mock(PreferenceSwipeFeedMapper.class);
		SwipeTagPreparationService tags = mock(SwipeTagPreparationService.class);
		when(currentUserProvider.getIfAvailable()).thenReturn(() -> new CurrentUser(userId, "min@example.com"));
		when(placeClient.fetch(org.mockito.ArgumentMatchers.any())).thenReturn(new TourismPlaceFeedResult(
			List.of(feedPlace("shop"), feedPlace("coast-1"), feedPlace("coast-2"), feedPlace("museum")), "next"
		));
		when(mapper.findReactedPlaceIds(userId.toString())).thenReturn(List.of("rated-coast"));
		when(mapper.findPlaceKinds(List.of("rated-coast"))).thenReturn(List.of(
			new SwipeFeedPlaceKindRow("rated-coast", 12, "coast", "nature_scene")
		));
		when(mapper.findPlaceKinds(List.of("shop", "coast-1", "coast-2", "museum"))).thenReturn(List.of(
			new SwipeFeedPlaceKindRow("shop", 38, "urban", "space_context"),
			new SwipeFeedPlaceKindRow("coast-1", 12, "coast", "nature_scene"),
			new SwipeFeedPlaceKindRow("coast-2", 12, "coast", "nature_scene"),
			new SwipeFeedPlaceKindRow("museum", 14, "museum", "history_culture")
		));

		var handler = new PreferenceSwipeFeedQueryHandler(
			currentUserProvider, placeClient, mapper, mock(FindFolloweePlaceReactionsQueryHandler.class), tags,
			mock(PlaceAccessibilityCacheService.class), mock(LegalRegionKtoCodeResolver.class)
		);
		var response = handler.handle(new SwipeFeedQuery(null, null, 2, true, null));

		assertThat(response.items()).extracting(item -> item.place().externalPlaceId())
			.containsExactly("museum", "coast-1");
		var request = org.mockito.ArgumentCaptor.forClass(TourismPlaceFeedRequest.class);
		org.mockito.Mockito.verify(placeClient).fetch(request.capture());
		assertThat(request.getValue().limit()).isEqualTo(100);
		assertThat(request.getValue().excludedPlaceIds()).containsExactly("rated-coast");
		org.mockito.Mockito.verify(tags).prepare(org.mockito.ArgumentMatchers.argThat(places -> places.size() == 2));
	}

	private TourismPlaceFeedItem feedPlace(String id) {
		return new TourismPlaceFeedItem(
			id, id, "부산", 35.1, 129.1, "https://img.example/" + id + ".jpg", "관광지", null, List.of()
		);
	}
}
