package com.soomgil.planning.application.handler;

import com.soomgil.planning.application.handler.ListChecklistsQueryHandler;
import com.soomgil.planning.application.handler.ReorderChecklistItemsCommandHandler;
import com.soomgil.planning.application.handler.CreateChecklistItemCommandHandler;
import com.soomgil.planning.application.handler.UpsertChecklistCommandHandler;
import com.soomgil.planning.infrastructure.persistence.mapper.ChecklistMapper;
import com.soomgil.planning.application.service.PlanningChecklistService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.soomgil.planning.api.dto.ChecklistMemberStatus;
import com.soomgil.planning.api.dto.PlanningMutationResponse;
import com.soomgil.planning.application.command.UpdateChecklistMemberStatusCommand;
import com.soomgil.planning.application.event.PlanningRealtimeEvent;
import com.soomgil.planning.application.service.PlanningAssembler;
import com.soomgil.planning.application.service.PlanningEventBroadcaster;
import com.soomgil.planning.application.service.TripMemberAccessChecker;
import com.soomgil.planning.domain.model.ChecklistItemRecord;
import com.soomgil.planning.domain.model.ChecklistMemberStatusRecord;
import com.soomgil.planning.infrastructure.persistence.mapper.ChecklistItemMapper;
import com.soomgil.planning.infrastructure.persistence.mapper.ChecklistMemberStatusMapper;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UpdateMemberStatusServiceTest {

	private final ChecklistItemMapper itemMapper = mock(ChecklistItemMapper.class);
	private final ChecklistMemberStatusMapper statusMapper = mock(ChecklistMemberStatusMapper.class);
	private final PlanningAssembler assembler = mock(PlanningAssembler.class);
	private final TripMemberAccessChecker accessChecker = mock(TripMemberAccessChecker.class);
	private final PlanningEventBroadcaster broadcaster = mock(PlanningEventBroadcaster.class);

	private final PlanningChecklistService handler =
		new PlanningChecklistService(
		mock(ChecklistMapper.class),
		itemMapper,
		assembler,
		accessChecker,
		broadcaster,
		statusMapper,
		mock(UpsertChecklistCommandHandler.class),
		mock(CreateChecklistItemCommandHandler.class),
		mock(ReorderChecklistItemsCommandHandler.class),
		mock(ListChecklistsQueryHandler.class)
	);

	@Test
	@DisplayName("first touch: 기존 멤버 상태가 없으면 INSERT한다")
	void firstTouchInserts() {
		UUID tripId = UUID.randomUUID();
		UUID checklistId = UUID.randomUUID();
		UUID itemId = UUID.randomUUID();
		UUID actorId = UUID.randomUUID();
		ChecklistItemRecord item = new ChecklistItemRecord(itemId, checklistId, 0, "본문",
			actorId, actorId, null, null, Instant.now(), Instant.now());

		when(itemMapper.findById(itemId)).thenReturn(Optional.of(item));
		when(statusMapper.findByItemIdAndUserId(itemId, actorId)).thenReturn(Optional.empty());
		ChecklistMemberStatus stubStatus = new ChecklistMemberStatus(null, true, null, null);
		when(assembler.toMemberStatusDto(any(ChecklistMemberStatusRecord.class))).thenReturn(stubStatus);
		PlanningMutationResponse stubResponse = new PlanningMutationResponse(
			tripId, null, null, false, false, null, null, null, stubStatus);
		when(assembler.toMutationResponse(eq(tripId), any(ChecklistMemberStatus.class)))
			.thenReturn(stubResponse);

		PlanningMutationResponse result = handler.updateMemberStatus(new UpdateChecklistMemberStatusCommand(
			tripId, checklistId, itemId, actorId, true
		));

		assertThat(result).isSameAs(stubResponse);
		verify(statusMapper).insert(eq(itemId), eq(actorId), eq(true), any(), eq(actorId), any());
		verify(statusMapper, never()).updateStatus(any(), any(), anyBoolean(), any(), any(), any());
		verify(broadcaster).broadcast(any(PlanningRealtimeEvent.class));
	}

	@Test
	@DisplayName("기존 멤버 상태가 있으면 UPDATE한다")
	void existingStatusUpdates() {
		UUID tripId = UUID.randomUUID();
		UUID checklistId = UUID.randomUUID();
		UUID itemId = UUID.randomUUID();
		UUID actorId = UUID.randomUUID();
		ChecklistItemRecord item = new ChecklistItemRecord(itemId, checklistId, 0, "본문",
			actorId, actorId, null, null, Instant.now(), Instant.now());
		ChecklistMemberStatusRecord existing = new ChecklistMemberStatusRecord(itemId, actorId,
			false, null, actorId, Instant.now());

		when(itemMapper.findById(itemId)).thenReturn(Optional.of(item));
		when(statusMapper.findByItemIdAndUserId(itemId, actorId)).thenReturn(Optional.of(existing));
		ChecklistMemberStatus stubStatus = new ChecklistMemberStatus(null, true, null, null);
		when(assembler.toMemberStatusDto(any(ChecklistMemberStatusRecord.class))).thenReturn(stubStatus);
		PlanningMutationResponse stubResponse = new PlanningMutationResponse(
			tripId, null, null, false, false, null, null, null, stubStatus);
		when(assembler.toMutationResponse(eq(tripId), any(ChecklistMemberStatus.class)))
			.thenReturn(stubResponse);

		PlanningMutationResponse result = handler.updateMemberStatus(new UpdateChecklistMemberStatusCommand(
			tripId, checklistId, itemId, actorId, true
		));

		assertThat(result).isSameAs(stubResponse);
		verify(statusMapper).updateStatus(eq(itemId), eq(actorId), eq(true), any(), eq(actorId), any());
		verify(statusMapper, never()).insert(any(), any(), anyBoolean(), any(), any(), any());
	}
}
