package com.soomgil.itinerary.application.service;

import com.soomgil.itinerary.application.command.dto.DeleteMapDrawingsCommand;
import com.soomgil.itinerary.application.command.dto.CreateMapDrawingCommand;
import com.soomgil.itinerary.application.command.dto.DeleteMapDrawingCommand;
import com.soomgil.itinerary.application.command.dto.ItineraryMutationResult;
import com.soomgil.itinerary.application.command.dto.UpdateMapDrawingCommand;
import com.soomgil.itinerary.application.command.handler.CreateMapDrawingHandler;
import com.soomgil.itinerary.application.command.handler.DeleteMapDrawingHandler;
import com.soomgil.itinerary.application.command.handler.UpdateMapDrawingHandler;
import org.springframework.stereotype.Service;

/** 지도 도형 편집을 기존 협업 명령에 위임한다. */
@Service
public class MapDrawingService {

	private final CreateMapDrawingHandler createMapDrawingHandler;
	private final UpdateMapDrawingHandler updateMapDrawingHandler;
	private final DeleteMapDrawingHandler deleteMapDrawingHandler;

	public MapDrawingService(
		CreateMapDrawingHandler createMapDrawingHandler,
		UpdateMapDrawingHandler updateMapDrawingHandler,
		DeleteMapDrawingHandler deleteMapDrawingHandler
	) {
		this.createMapDrawingHandler = createMapDrawingHandler;
		this.updateMapDrawingHandler = updateMapDrawingHandler;
		this.deleteMapDrawingHandler = deleteMapDrawingHandler;
	}

	public ItineraryMutationResult createDrawing(CreateMapDrawingCommand command) {
		return createMapDrawingHandler.handle(command);
	}

	public ItineraryMutationResult updateDrawing(UpdateMapDrawingCommand command) {
		return updateMapDrawingHandler.handle(command);
	}

	public ItineraryMutationResult deleteDrawing(DeleteMapDrawingCommand command) {
		return deleteMapDrawingHandler.handle(command);
	}

	public ItineraryMutationResult deleteDrawings(DeleteMapDrawingsCommand command) {
		return deleteMapDrawingHandler.handle(command);
	}

}
