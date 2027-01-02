package com.soomgil.trip.application.port;

import java.util.List;
import java.util.UUID;

/** 초대로 만난 여행방 멤버를 서로 팔로우하도록 social 모듈에 요청하는 application port. */
public interface TripCompanionConnector {

	/**
	 * 새 멤버와 기존 멤버를 서로 연결한다. 기존 멤버끼리의 관계는 바꾸지 않는다.
	 *
	 * @param newMemberUserId 방금 참여한 사용자
	 * @param existingMemberUserIds 참여 전부터 있던 활성 멤버
	 */
	void connect(UUID newMemberUserId, List<UUID> existingMemberUserIds);
}
