package com.soomgil.tourismsource.matching;

/**
 * 공모전 수상작 사진 매칭 command를 처리하는 application 계약.
 */
public interface ContestAwardPhotoMatchingCommandHandler {

	ContestAwardPhotoMatchingResult handle(ContestAwardPhotoMatchingCommand command);
}
