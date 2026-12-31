package com.soomgil.itinerary.infrastructure.persistence.mapper;

import com.soomgil.global.persistence.GeneratedKey;
import com.soomgil.itinerary.application.port.ItineraryDayCreate;
import com.soomgil.itinerary.application.port.ItineraryDayOrderUpdate;
import com.soomgil.itinerary.application.port.ItineraryDayReadModel;
import com.soomgil.itinerary.application.port.ItineraryDayUpdate;
import com.soomgil.itinerary.application.port.ItineraryItemCreate;
import com.soomgil.itinerary.application.port.ItineraryItemOrderUpdate;
import com.soomgil.itinerary.application.port.ItineraryItemReadModel;
import com.soomgil.itinerary.application.port.ItineraryItemUpdate;
import com.soomgil.itinerary.application.port.MapDrawingCreate;
import com.soomgil.itinerary.application.port.MapDrawingUpdate;
import com.soomgil.itinerary.application.port.MapDrawingUpdateResult;
import com.soomgil.itinerary.application.port.MapDrawingSnapshotUpdate;
import com.soomgil.itinerary.application.port.RouteMatchRequestLog;
import com.soomgil.itinerary.application.port.RouteSegmentCreate;
import com.soomgil.itinerary.application.port.RouteSegmentUpdate;
import com.soomgil.itinerary.application.port.RouteSegmentUpdateResult;
import com.soomgil.itinerary.application.port.RouteSegmentSnapshotUpdate;
import com.soomgil.itinerary.infrastructure.persistence.row.ItineraryItemRow;
import java.time.Instant;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 일정 day/item 쓰기 SQL mapper.
 */
@Mapper
public interface ItineraryCommandMapper {

	/**
	 * trip itinerary version을 조건부로 증가시킨다.
	 *
	 * @param tripId 여행방 ID
	 * @param baseVersion 요청 base version
	 * @param updatedAt 갱신 시각
	 * @return 증가된 version, 불일치하면 null
	 */
	default Long incrementItineraryVersion(UUID tripId, long baseVersion, Instant updatedAt) {
		return updateItineraryVersion(tripId, baseVersion, updatedAt) == 1 ? baseVersion + 1 : null;
	}

	int updateItineraryVersion(
		@Param("tripId") UUID tripId,
		@Param("baseVersion") long baseVersion,
		@Param("updatedAt") Instant updatedAt
	);

	/**
	 * trip itinerary version을 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @return 여행방이 없으면 null
	 */
	Long findItineraryVersion(@Param("tripId") UUID tripId);

	/**
	 * 일정 day를 추가한다.
	 *
	 * @param day 저장할 day
	 */
	void insertDay(@Param("day") ItineraryDayCreate day);

	/**
	 * itinerary day를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param dayId day ID
	 * @return day가 없으면 null
	 */
	ItineraryDayReadModel findDay(@Param("tripId") UUID tripId, @Param("dayId") UUID dayId);

	/**
	 * 일차 미정 day를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @return 존재하지 않으면 null
	 */
	ItineraryDayReadModel findUnscheduledDay(@Param("tripId") UUID tripId);

	/**
	 * itinerary day를 수정하고 수정 후 값을 반환한다.
	 *
	 * @param update 수정 모델
	 * @return 수정된 day, 없으면 null
	 */
	default ItineraryDayReadModel updateDay(ItineraryDayUpdate update) {
		return updateDayRow(update) == 1 ? findDay(update.tripId(), update.dayId()) : null;
	}

	int updateDayRow(@Param("update") ItineraryDayUpdate update);

	/**
	 * day에 남아 있는 active item 수를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param dayId day ID
	 * @return active item 수
	 */
	long countActiveItemsByDay(@Param("tripId") UUID tripId, @Param("dayId") UUID dayId);

	/**
	 * 비어 있는 itinerary day를 삭제한다.
	 *
	 * @param tripId 여행방 ID
	 * @param dayId day ID
	 * @return 삭제 row 수
	 */
	int deleteDay(@Param("tripId") UUID tripId, @Param("dayId") UUID dayId);

	/**
	 * 일정 item을 추가한다.
	 *
	 * @param item 저장할 item
	 */
	void insertItem(@Param("item") ItineraryItemCreate item);

	/**
	 * itinerary item을 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param itemId item ID
	 * @return item이 없으면 null
	 */
	ItineraryItemRow findItem(@Param("tripId") UUID tripId, @Param("itemId") UUID itemId);

	/**
	 * itinerary item을 수정하고 수정 후 값을 반환한다.
	 *
	 * @param update 수정 모델
	 * @return 수정된 item, 없으면 null
	 */
	default ItineraryItemRow updateItem(ItineraryItemUpdate update) {
		return updateItemRow(update) == 1 ? findItem(update.tripId(), update.itemId()) : null;
	}

	int updateItemRow(@Param("update") ItineraryItemUpdate update);

	/**
	 * 지도 도형을 추가한다.
	 *
	 * @param drawing 저장할 도형
	 */
	void insertMapDrawing(@Param("drawing") MapDrawingCreate drawing);

	/**
	 * route segment를 추가한다.
	 *
	 * @param route 저장할 route segment
	 */
	void insertRouteSegment(@Param("route") RouteSegmentCreate route);

	/**
	 * route segment를 수정하고 수정 후 값을 반환한다.
	 *
	 * @param update 수정 모델
	 * @return 수정된 route, 없으면 null
	 */
	default RouteSegmentUpdateResult updateRouteSegment(RouteSegmentUpdate update) {
		return updateRouteSegmentRow(update) == 1 ? findRouteSegment(update.tripId(), update.routeId()) : null;
	}

	int updateRouteSegmentRow(@Param("update") RouteSegmentUpdate update);

	default RouteSegmentUpdateResult applyRouteSegmentSnapshot(RouteSegmentSnapshotUpdate update) {
		return applyRouteSegmentSnapshotRow(update) == 1 ? findRouteSegment(update.tripId(), update.routeId()) : null;
	}

	int applyRouteSegmentSnapshotRow(@Param("update") RouteSegmentSnapshotUpdate update);

	RouteSegmentUpdateResult findRouteSegment(@Param("tripId") UUID tripId, @Param("routeId") UUID routeId);

	/**
	 * route map matching 요청 이력을 추가한다.
	 *
	 * @param request 저장할 요청 이력
	 * @return 저장된 요청 이력 ID
	 */
	default Long insertRouteMatchRequest(RouteMatchRequestLog request) {
		GeneratedKey key = new GeneratedKey();
		insertRouteMatchRequestRow(request, key);
		return key.getValue();
	}

	void insertRouteMatchRequestRow(@Param("request") RouteMatchRequestLog request, @Param("key") GeneratedKey key);

	/**
	 * active route segment 존재 여부를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param routeId route ID
	 * @return 존재 여부
	 */
	boolean existsActiveRouteSegment(@Param("tripId") UUID tripId, @Param("routeId") UUID routeId);

	/**
	 * route segment를 soft delete 처리한다.
	 *
	 * @param tripId 여행방 ID
	 * @param routeId route ID
	 * @param deletedByUserId 삭제 사용자 ID
	 * @param deletedAt 삭제 시각
	 * @return 삭제 row 수
	 */
	int softDeleteRouteSegment(
		@Param("tripId") UUID tripId,
		@Param("routeId") UUID routeId,
		@Param("deletedByUserId") UUID deletedByUserId,
		@Param("deletedAt") Instant deletedAt
	);

	/**
	 * active map drawing 존재 여부를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param drawingId drawing ID
	 * @return 존재 여부
	 */
	boolean existsActiveMapDrawing(@Param("tripId") UUID tripId, @Param("drawingId") UUID drawingId);

	/**
	 * map drawing을 soft delete 처리한다.
	 *
	 * @param tripId 여행방 ID
	 * @param drawingId drawing ID
	 * @param deletedByUserId 삭제 사용자 ID
	 * @param deletedAt 삭제 시각
	 * @return 삭제 row 수
	 */
	int softDeleteMapDrawing(
		@Param("tripId") UUID tripId,
		@Param("drawingId") UUID drawingId,
		@Param("deletedByUserId") UUID deletedByUserId,
		@Param("deletedAt") Instant deletedAt
	);

	/**
	 * map drawing을 수정하고 수정 후 값을 반환한다.
	 *
	 * @param update 수정 모델
	 * @return 수정된 drawing, 조건 불일치 시 null
	 */
	default MapDrawingUpdateResult updateMapDrawing(MapDrawingUpdate update) {
		return updateMapDrawingRow(update) == 1 ? findMapDrawing(update.tripId(), update.drawingId()) : null;
	}

	int updateMapDrawingRow(@Param("update") MapDrawingUpdate update);

	default MapDrawingUpdateResult applyMapDrawingSnapshot(MapDrawingSnapshotUpdate update) {
		return applyMapDrawingSnapshotRow(update) == 1 ? findMapDrawing(update.tripId(), update.drawingId()) : null;
	}

	int applyMapDrawingSnapshotRow(@Param("update") MapDrawingSnapshotUpdate update);

	MapDrawingUpdateResult findMapDrawing(@Param("tripId") UUID tripId, @Param("drawingId") UUID drawingId);

	/**
	 * 일정 day 존재 여부를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param dayId 일정 day ID
	 * @return 존재 여부
	 */
	boolean existsDay(@Param("tripId") UUID tripId, @Param("dayId") UUID dayId);

	/**
	 * 여행방 itinerary day 수를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @return day 수
	 */
	long countDays(@Param("tripId") UUID tripId);

	/**
	 * 일정 item 존재 여부를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param itemId 일정 item ID
	 * @return 존재 여부
	 */
	boolean existsItem(@Param("tripId") UUID tripId, @Param("itemId") UUID itemId);

	/**
	 * item에 연결된 active route ID 목록을 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @param itemId item ID
	 * @return 연결 route ID 목록
	 */
	java.util.List<UUID> findActiveRouteIdsByItem(@Param("tripId") UUID tripId, @Param("itemId") UUID itemId);

	/**
	 * itinerary item을 soft delete 처리한다.
	 *
	 * @param tripId 여행방 ID
	 * @param itemId item ID
	 * @param deletedByUserId 삭제 사용자 ID
	 * @param deletedAt 삭제 시각
	 * @return 삭제 row 수
	 */
	int softDeleteItem(
		@Param("tripId") UUID tripId,
		@Param("itemId") UUID itemId,
		@Param("deletedByUserId") UUID deletedByUserId,
		@Param("deletedAt") Instant deletedAt
	);

	int restoreItem(
		@Param("tripId") UUID tripId,
		@Param("itemId") UUID itemId,
		@Param("updatedByUserId") UUID updatedByUserId,
		@Param("updatedAt") Instant updatedAt
	);

	int restoreMapDrawing(
		@Param("tripId") UUID tripId,
		@Param("drawingId") UUID drawingId,
		@Param("updatedByUserId") UUID updatedByUserId,
		@Param("updatedAt") Instant updatedAt
	);

	int restoreRouteSegment(
		@Param("tripId") UUID tripId,
		@Param("routeId") UUID routeId,
		@Param("updatedByUserId") UUID updatedByUserId,
		@Param("updatedAt") Instant updatedAt
	);

	/**
	 * 삭제되지 않은 일정 item 수를 조회한다.
	 *
	 * @param tripId 여행방 ID
	 * @return active item 수
	 */
	long countActiveItems(@Param("tripId") UUID tripId);

	/**
	 * 일정 day sort order를 갱신한다.
	 *
	 * @param update 갱신할 day 순서
	 */
	void updateDayOrder(@Param("update") ItineraryDayOrderUpdate update);

	/**
	 * 일정 item day 소속과 sort order를 갱신한다.
	 *
	 * @param update 갱신할 item 순서
	 */
	void updateItemOrder(@Param("update") ItineraryItemOrderUpdate update);
}
