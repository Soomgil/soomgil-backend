package com.soomgil.preference.application.command.handler;

import com.soomgil.preference.application.command.dto.RemoveSwipeReactionCommand;

/**
 * 장소 반응 취소 command를 처리하는 application 계약.
 */
public interface RemoveSwipeReactionCommandHandler {

	void handle(RemoveSwipeReactionCommand command);
}
