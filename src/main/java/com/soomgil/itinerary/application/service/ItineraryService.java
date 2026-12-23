package com.soomgil.itinerary.application.service;

import com.soomgil.itinerary.application.command.dto.CreateItineraryDayCommand;
import com.soomgil.itinerary.application.command.dto.CreateItineraryItemCommand;
import com.soomgil.itinerary.application.command.dto.DeleteItineraryDayCommand;
import com.soomgil.itinerary.application.command.dto.DeleteItineraryItemCommand;
import com.soomgil.itinerary.application.command.dto.DeleteRouteSegmentCommand;
import com.soomgil.itinerary.application.command.dto.ItineraryMutationResult;
import com.soomgil.itinerary.application.command.dto.MapMatchRouteCommand;
import com.soomgil.itinerary.application.command.dto.MapMatchRouteResult;
import com.soomgil.itinerary.application.command.dto.ReorderItineraryCommand;
import com.soomgil.itinerary.application.command.dto.UpdateItineraryDayCommand;
import com.soomgil.itinerary.application.command.dto.UpdateItineraryItemCommand;
import com.soomgil.itinerary.application.command.dto.UpdateRouteSegmentCommand;
import com.soomgil.itinerary.application.command.handler.CreateItineraryDayHandler;
import com.soomgil.itinerary.application.command.handler.CreateItineraryItemHandler;
import com.soomgil.itinerary.application.command.handler.DeleteItineraryDayHandler;
import com.soomgil.itinerary.application.command.handler.DeleteItineraryItemHandler;
import com.soomgil.itinerary.application.command.handler.DeleteRouteSegmentHandler;
import com.soomgil.itinerary.application.command.handler.MapMatchRouteHandler;
import com.soomgil.itinerary.application.command.handler.ReorderItineraryHandler;
import com.soomgil.itinerary.application.command.handler.UpdateItineraryDayHandler;
import com.soomgil.itinerary.application.command.handler.UpdateItineraryItemHandler;
import com.soomgil.itinerary.application.command.handler.UpdateRouteSegmentHandler;
import com.soomgil.itinerary.application.query.dto.FindItineraryQuery;
import com.soomgil.itinerary.application.query.dto.ItineraryView;
import com.soomgil.itinerary.application.query.handler.FindItineraryHandler;
import org.springframework.stereotype.Service;

/** 일정 조회와 협업 편집 유스케이스의 API 진입점을 제공한다. */
@Service
public class ItineraryService {

	private final CreateItineraryDayHandler createItineraryDayHandler;
	private final CreateItineraryItemHandler createItineraryItemHandler;
	private final ReorderItineraryHandler reorderItineraryHandler;
	private final MapMatchRouteHandler mapMatchRouteHandler;
	private final FindItineraryHandler findItineraryHandler;
	private final DeleteRouteSegmentHandler deleteRouteSegmentHandler;
	private final UpdateItineraryDayHandler updateItineraryDayHandler;
	private final DeleteItineraryItemHandler deleteItineraryItemHandler;
	private final UpdateItineraryItemHandler updateItineraryItemHandler;
	private final DeleteItineraryDayHandler deleteItineraryDayHandler;
	private final UpdateRouteSegmentHandler updateRouteSegmentHandler;

	public ItineraryService(
		CreateItineraryDayHandler createItineraryDayHandler,
		CreateItineraryItemHandler createItineraryItemHandler,
		ReorderItineraryHandler reorderItineraryHandler,
		MapMatchRouteHandler mapMatchRouteHandler,
		FindItineraryHandler findItineraryHandler,
		DeleteRouteSegmentHandler deleteRouteSegmentHandler,
		UpdateItineraryDayHandler updateItineraryDayHandler,
		DeleteItineraryItemHandler deleteItineraryItemHandler,
		UpdateItineraryItemHandler updateItineraryItemHandler,
		DeleteItineraryDayHandler deleteItineraryDayHandler,
		UpdateRouteSegmentHandler updateRouteSegmentHandler
	) {
		this.createItineraryDayHandler = createItineraryDayHandler;
		this.createItineraryItemHandler = createItineraryItemHandler;
		this.reorderItineraryHandler = reorderItineraryHandler;
		this.mapMatchRouteHandler = mapMatchRouteHandler;
		this.findItineraryHandler = findItineraryHandler;
		this.deleteRouteSegmentHandler = deleteRouteSegmentHandler;
		this.updateItineraryDayHandler = updateItineraryDayHandler;
		this.deleteItineraryItemHandler = deleteItineraryItemHandler;
		this.updateItineraryItemHandler = updateItineraryItemHandler;
		this.deleteItineraryDayHandler = deleteItineraryDayHandler;
		this.updateRouteSegmentHandler = updateRouteSegmentHandler;
	}

	public ItineraryMutationResult createDay(CreateItineraryDayCommand command) {
		return createItineraryDayHandler.handle(command);
	}

	public ItineraryMutationResult createItem(CreateItineraryItemCommand command) {
		return createItineraryItemHandler.handle(command);
	}

	public ItineraryMutationResult reorder(ReorderItineraryCommand command) {
		return reorderItineraryHandler.handle(command);
	}

	public MapMatchRouteResult matchRoute(MapMatchRouteCommand command) {
		return mapMatchRouteHandler.handle(command);
	}

	public ItineraryView findItinerary(FindItineraryQuery query) {
		return findItineraryHandler.handle(query);
	}

	public ItineraryMutationResult deleteRouteSegment(DeleteRouteSegmentCommand command) {
		return deleteRouteSegmentHandler.handle(command);
	}

	public ItineraryMutationResult updateDay(UpdateItineraryDayCommand command) {
		return updateItineraryDayHandler.handle(command);
	}

	public ItineraryMutationResult deleteItem(DeleteItineraryItemCommand command) {
		return deleteItineraryItemHandler.handle(command);
	}

	public ItineraryMutationResult updateItem(UpdateItineraryItemCommand command) {
		return updateItineraryItemHandler.handle(command);
	}

	public ItineraryMutationResult deleteDay(DeleteItineraryDayCommand command) {
		return deleteItineraryDayHandler.handle(command);
	}

	public ItineraryMutationResult updateRouteSegment(UpdateRouteSegmentCommand command) {
		return updateRouteSegmentHandler.handle(command);
	}
}
