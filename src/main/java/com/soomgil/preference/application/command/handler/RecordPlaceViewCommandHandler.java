package com.soomgil.preference.application.command.handler;

import com.soomgil.preference.application.command.dto.RecordPlaceViewCommand;

/**
 * 본 장소 기록 command를 처리하는 application 계약.
 */
public interface RecordPlaceViewCommandHandler {

	void handle(RecordPlaceViewCommand command);
}
