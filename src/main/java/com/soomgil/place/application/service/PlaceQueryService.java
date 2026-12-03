package com.soomgil.place.application.service;

import com.soomgil.place.api.dto.PagedPlaceSummary;
import com.soomgil.place.api.dto.PlaceDetail;
import com.soomgil.place.api.dto.RegionViewportResponse;
import com.soomgil.place.application.query.dto.PlaceDetailQuery;
import com.soomgil.place.application.query.dto.PlaceSearchQuery;
import com.soomgil.place.application.query.dto.PopularPlacesQuery;
import com.soomgil.place.application.query.handler.PlaceDetailQueryHandler;
import com.soomgil.place.application.query.handler.PlaceSearchQueryHandler;
import com.soomgil.place.application.query.handler.PopularPlacesQueryHandler;
import com.soomgil.place.application.query.handler.RegionViewportQueryHandler;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 장소 검색과 상세, 인기 장소 및 지도 조회를 제공한다. */
@Service
public class PlaceQueryService {

	private final PlaceSearchQueryHandler placeSearchQueryHandler;
	private final PlaceDetailQueryHandler placeDetailQueryHandler;
	private final PopularPlacesQueryHandler popularPlacesQueryHandler;
	private final RegionViewportQueryHandler regionViewportQueryHandler;

	public PlaceQueryService(
		PlaceSearchQueryHandler placeSearchQueryHandler,
		PlaceDetailQueryHandler placeDetailQueryHandler,
		PopularPlacesQueryHandler popularPlacesQueryHandler,
		RegionViewportQueryHandler regionViewportQueryHandler
	) {
		this.placeSearchQueryHandler = placeSearchQueryHandler;
		this.placeDetailQueryHandler = placeDetailQueryHandler;
		this.popularPlacesQueryHandler = popularPlacesQueryHandler;
		this.regionViewportQueryHandler = regionViewportQueryHandler;
	}

	public PagedPlaceSummary search(PlaceSearchQuery query) {
		return placeSearchQueryHandler.handle(query);
	}

	public PlaceDetail findDetail(PlaceDetailQuery query) {
		return placeDetailQueryHandler.handle(query);
	}

	public PagedPlaceSummary listPopular(PopularPlacesQuery query) {
		return popularPlacesQueryHandler.handle(query);
	}

	public Optional<RegionViewportResponse> findRegionViewport(String legalRegionCode) {
		return regionViewportQueryHandler.handle(legalRegionCode);
	}
}
