package com.soomgil.planning.application.service;

import com.soomgil.global.error.ErrorCode;
import com.soomgil.planning.api.dto.Checklist;
import com.soomgil.planning.api.dto.ChecklistItem;
import com.soomgil.planning.api.dto.ChecklistMemberStatus;
import com.soomgil.planning.api.dto.PlanningMutationResponse;
import com.soomgil.planning.application.command.CreateChecklistItemCommand;
import com.soomgil.planning.application.command.DeleteChecklistCommand;
import com.soomgil.planning.application.command.DeleteChecklistItemCommand;
import com.soomgil.planning.application.command.ReorderChecklistItemsCommand;
import com.soomgil.planning.application.command.UpdateChecklistItemCommand;
import com.soomgil.planning.application.command.UpdateChecklistMemberStatusCommand;
import com.soomgil.planning.application.command.UpsertChecklistCommand;
import com.soomgil.planning.application.event.ChecklistDeletedEvent;
import com.soomgil.planning.application.event.ChecklistItemDeletedEvent;
import com.soomgil.planning.application.event.ChecklistItemUpdatedEvent;
import com.soomgil.planning.application.event.ChecklistMemberStatusUpdatedEvent;
import com.soomgil.planning.application.handler.CreateChecklistItemCommandHandler;
import com.soomgil.planning.application.handler.ListChecklistsQueryHandler;
import com.soomgil.planning.application.handler.ReorderChecklistItemsCommandHandler;
import com.soomgil.planning.application.handler.UpsertChecklistCommandHandler;
import com.soomgil.planning.application.query.ListChecklistsQuery;
import com.soomgil.planning.application.service.PlanningAssembler;
import com.soomgil.planning.application.service.PlanningEventBroadcaster;
import com.soomgil.planning.application.service.TripMemberAccessChecker;
import com.soomgil.planning.domain.model.ChecklistItemRecord;
import com.soomgil.planning.domain.model.ChecklistMemberStatusRecord;
import com.soomgil.planning.domain.model.ChecklistRecord;
import com.soomgil.planning.domain.model.PlanningException;
import com.soomgil.planning.infrastructure.persistence.mapper.ChecklistItemMapper;
import com.soomgil.planning.infrastructure.persistence.mapper.ChecklistMapper;
import com.soomgil.planning.infrastructure.persistence.mapper.ChecklistMemberStatusMapper;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 여행 체크리스트와 항목 상태를 관리한다. */
@Service
public class PlanningChecklistService {

	private final ChecklistMapper checklistMapper;
	private final ChecklistItemMapper itemMapper;
	private final PlanningAssembler assembler;
	private final TripMemberAccessChecker accessChecker;
	private final PlanningEventBroadcaster broadcaster;
	private final ChecklistMemberStatusMapper statusMapper;
	private final UpsertChecklistCommandHandler upsertChecklistCommandHandler;
	private final CreateChecklistItemCommandHandler createChecklistItemCommandHandler;
	private final ReorderChecklistItemsCommandHandler reorderChecklistItemsCommandHandler;
	private final ListChecklistsQueryHandler listChecklistsQueryHandler;

	public PlanningChecklistService(
		ChecklistMapper checklistMapper,
		ChecklistItemMapper itemMapper,
		PlanningAssembler assembler,
		TripMemberAccessChecker accessChecker,
		PlanningEventBroadcaster broadcaster,
		ChecklistMemberStatusMapper statusMapper,
		UpsertChecklistCommandHandler upsertChecklistCommandHandler,
		CreateChecklistItemCommandHandler createChecklistItemCommandHandler,
		ReorderChecklistItemsCommandHandler reorderChecklistItemsCommandHandler,
		ListChecklistsQueryHandler listChecklistsQueryHandler
	) {
		this.checklistMapper = checklistMapper;
		this.itemMapper = itemMapper;
		this.assembler = assembler;
		this.accessChecker = accessChecker;
		this.broadcaster = broadcaster;
		this.statusMapper = statusMapper;
		this.upsertChecklistCommandHandler = upsertChecklistCommandHandler;
		this.createChecklistItemCommandHandler = createChecklistItemCommandHandler;
		this.reorderChecklistItemsCommandHandler = reorderChecklistItemsCommandHandler;
		this.listChecklistsQueryHandler = listChecklistsQueryHandler;
	}

	/**
	 * {@link DeleteChecklistCommand}를 처리한다.
	 *
	 * <p>checklist를 soft delete하고 연결된 모든 활성 item도 cascade로 soft delete한다.
	 * 찾을 수 없거나 이미 삭제된 checklist는 {@link ErrorCode#PLANNING_CHECKLIST_NOT_FOUND}.
	 */
	@Transactional
	public PlanningMutationResponse deleteChecklist(DeleteChecklistCommand command) {
		accessChecker.requireMember(command.tripId(), command.actorUserId());

		ChecklistRecord record = checklistMapper.findById(command.checklistId())
			.filter(r -> !r.isDeleted())
			.orElseThrow(() -> new PlanningException(ErrorCode.PLANNING_CHECKLIST_NOT_FOUND));

		Instant now = Instant.now();
		checklistMapper.softDelete(record.id(), command.actorUserId(), now);
		itemMapper.softDeleteByChecklistId(record.id(), command.actorUserId(), now);

		ChecklistRecord tombstone = new ChecklistRecord(record.id(), record.tripId(),
			record.scopeType(), record.itineraryDayId(), record.title(),
			record.createdByUserId(), command.actorUserId(), command.actorUserId(),
			now, record.createdAt(), now);
		Checklist dto = assembler.toChecklistDto(tombstone, List.of(), Map.of());
		PlanningMutationResponse response = assembler.toMutationResponse(command.tripId(), dto);
		broadcaster.broadcast(new ChecklistDeletedEvent(command.tripId(),
			command.actorUserId(), record.id()));
		return response;
	}

	/**
	 * {@link UpdateChecklistItemCommand}를 처리한다.
	 *
	 * <p>{@code content}/{@code sortOrder}가 null이면 SQL COALESCE로 기존값을 유지한다.
	 * 둘 중 하나 이상을 변경한다. member status 목록은 mutation 대상이 아니므로 빈 상태로 응답한다.
	 * 조회 API를 통해 다시 fetch하는 것을 전제로 한다.
	 */
	@Transactional
	public PlanningMutationResponse updateItem(UpdateChecklistItemCommand command) {
		accessChecker.requireMember(command.tripId(), command.actorUserId());

		ChecklistItemRecord record = itemMapper.findById(command.itemId())
			.filter(r -> !r.isDeleted())
			.orElseThrow(() -> new PlanningException(ErrorCode.PLANNING_ITEM_NOT_FOUND));

		Instant now = Instant.now();
		itemMapper.update(command.itemId(), command.content(),
			command.sortOrder(), command.actorUserId(), now);

		Integer newSortOrder = command.sortOrder() != null ? command.sortOrder() : record.sortOrder();
		String newContent = command.content() != null ? command.content() : record.content();
		ChecklistItemRecord updated = new ChecklistItemRecord(record.id(), record.checklistId(),
			newSortOrder, newContent, record.createdByUserId(), command.actorUserId(),
			record.deletedByUserId(), record.deletedAt(), record.createdAt(), now);

		ChecklistItem dto = assembler.toItemDto(updated, List.of());
		PlanningMutationResponse response = assembler.toMutationResponse(command.tripId(), dto);
		broadcaster.broadcast(new ChecklistItemUpdatedEvent(command.tripId(),
			command.actorUserId(), command.checklistId(), dto));
		return response;
	}

	/**
	 * {@link DeleteChecklistItemCommand}를 처리한다.
	 *
	 * <p>식별자로 item을 찾고 soft delete한다.
	 *
	 * <p>이 handler는 {@code @ResponseStatus(NO_CONTENT) void}로 반환되는 controller endpoint의
	 * underlying command handler로 사용될 수도 있고, mutation 응답이 필요한 경우를 위해
	 * {@link PlanningMutationResponse}를 반환한다. controller의 선택에 따라 무시 가능.
	 */
	@Transactional
	public PlanningMutationResponse deleteItem(DeleteChecklistItemCommand command) {
		accessChecker.requireMember(command.tripId(), command.actorUserId());

		ChecklistItemRecord record = itemMapper.findById(command.itemId())
			.filter(r -> !r.isDeleted())
			.orElseThrow(() -> new PlanningException(ErrorCode.PLANNING_ITEM_NOT_FOUND));

		Instant now = Instant.now();
		itemMapper.softDelete(record.id(), command.actorUserId(), now);

		ChecklistItemRecord tombstone = new ChecklistItemRecord(record.id(), record.checklistId(),
			record.sortOrder(), record.content(), record.createdByUserId(),
			command.actorUserId(), command.actorUserId(), now, record.createdAt(), now);
		ChecklistItem dto = assembler.toItemDto(tombstone, List.of());
		PlanningMutationResponse response = assembler.toMutationResponse(command.tripId(), dto);
		broadcaster.broadcast(new ChecklistItemDeletedEvent(command.tripId(),
			command.actorUserId(), command.checklistId(), record.id()));
		return response;
	}

	/**
	 * {@link UpdateChecklistMemberStatusCommand}를 처리한다.
	 *
	 * <p>현재 사용자의 checklist item 완료 상태를 토글한다.
	 * 기존 member status row가 있으면 UPDATE, 없으면 first touch로 INSERT.
	 * DBML에 version 컬럼이 없으므로 optimistic lock은 수행하지 않는다.
	 */
	@Transactional
	public PlanningMutationResponse updateMemberStatus(UpdateChecklistMemberStatusCommand command) {
		accessChecker.requireMember(command.tripId(), command.actorUserId());

		ChecklistItemRecord item = itemMapper.findById(command.checklistItemId())
			.filter(r -> !r.isDeleted())
			.orElseThrow(() -> new PlanningException(ErrorCode.PLANNING_ITEM_NOT_FOUND));

		Instant now = Instant.now();
		Instant completedAt = command.isCompleted() ? now : null;
		Optional<ChecklistMemberStatusRecord> existing = statusMapper.findByItemIdAndUserId(
			command.checklistItemId(), command.actorUserId());

		ChecklistMemberStatusRecord result;
		if (existing.isEmpty()) {
			statusMapper.insert(command.checklistItemId(), command.actorUserId(),
				command.isCompleted(), completedAt, command.actorUserId(), now);
			result = new ChecklistMemberStatusRecord(command.checklistItemId(),
				command.actorUserId(), command.isCompleted(), completedAt,
				command.actorUserId(), now);
		} else {
			statusMapper.updateStatus(command.checklistItemId(), command.actorUserId(),
				command.isCompleted(), completedAt, command.actorUserId(), now);
			result = new ChecklistMemberStatusRecord(command.checklistItemId(),
				command.actorUserId(), command.isCompleted(), completedAt,
				command.actorUserId(), now);
		}

		ChecklistMemberStatus dto = assembler.toMemberStatusDto(result);
		PlanningMutationResponse response = assembler.toMutationResponse(command.tripId(), dto);
		broadcaster.broadcast(new ChecklistMemberStatusUpdatedEvent(command.tripId(),
			command.actorUserId(), command.checklistId(), command.checklistItemId(), dto));
		return response;
	}

	public PlanningMutationResponse upsertChecklist(UpsertChecklistCommand command) {
		return upsertChecklistCommandHandler.handle(command);
	}

	public PlanningMutationResponse createItem(CreateChecklistItemCommand command) {
		return createChecklistItemCommandHandler.handle(command);
	}

	public PlanningMutationResponse reorderItems(ReorderChecklistItemsCommand command) {
		return reorderChecklistItemsCommandHandler.handle(command);
	}

	public List<Checklist> listChecklists(ListChecklistsQuery query) {
		return listChecklistsQueryHandler.handle(query);
	}
}
