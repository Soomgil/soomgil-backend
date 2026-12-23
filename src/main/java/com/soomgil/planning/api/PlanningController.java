package com.soomgil.planning.api;

import com.soomgil.planning.application.service.PlanningChecklistService;
import com.soomgil.planning.application.service.PlanningNoteService;
import com.soomgil.common.api.ApiControllerSupport;
import com.soomgil.global.security.CurrentUser;
import com.soomgil.planning.api.dto.Checklist;
import com.soomgil.planning.api.dto.CreateChecklistItemRequest;
import com.soomgil.planning.api.dto.DeleteNoteRequest;
import com.soomgil.planning.api.dto.Note;
import com.soomgil.planning.api.dto.PlanningMutationResponse;
import com.soomgil.planning.api.dto.PlanningScopeType;
import com.soomgil.planning.api.dto.ReorderChecklistItemsRequest;
import com.soomgil.planning.api.dto.UpdateChecklistItemRequest;
import com.soomgil.planning.api.dto.UpdateChecklistMemberStatusRequest;
import com.soomgil.planning.api.dto.UpsertChecklistRequest;
import com.soomgil.planning.api.dto.UpsertNoteRequest;
import com.soomgil.planning.application.command.CreateChecklistItemCommand;
import com.soomgil.planning.application.command.DeleteChecklistCommand;
import com.soomgil.planning.application.command.DeleteChecklistItemCommand;
import com.soomgil.planning.application.command.DeleteNoteCommand;
import com.soomgil.planning.application.command.ReorderChecklistItemsCommand;
import com.soomgil.planning.application.command.UpdateChecklistItemCommand;
import com.soomgil.planning.application.command.UpdateChecklistMemberStatusCommand;
import com.soomgil.planning.application.command.UpsertChecklistCommand;
import com.soomgil.planning.application.command.UpsertNoteCommand;
import com.soomgil.planning.application.query.GetNoteQuery;
import com.soomgil.planning.application.query.ListChecklistsQuery;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 여행방 planning REST 엔드포인트.
 *
 * <p>note / checklist / checklist item / member status에 대한 CRUD를 노출한다.
 * 메모는 리소스 version으로 낙관적 잠금을 수행한다. 체크리스트와 개인 완료 상태는
 * MVP에서 last-write-wins 정책을 유지한다.
 * 권한은 handler 단에서 {@code TripMemberAccessChecker}로 검증한다.
 */
@Validated
@RestController
@RequestMapping("/api/v1/trips/{tripId}/planning")
@SecurityRequirement(name = "bearerAuth")
public class PlanningController extends ApiControllerSupport {

	private final PlanningNoteService planningNoteService;
	private final PlanningChecklistService planningChecklistService;

	public PlanningController(
		PlanningNoteService planningNoteService,
		PlanningChecklistService planningChecklistService
	) {
		this.planningNoteService = planningNoteService;
		this.planningChecklistService = planningChecklistService;
	}

	@GetMapping("/notes")
	public ResponseEntity<Note> getNote(
		@PathVariable UUID tripId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@RequestParam PlanningScopeType scopeType,
		@RequestParam(required = false) UUID itineraryDayId
	) {
		return planningNoteService.findNote(new GetNoteQuery(
			tripId, scopeType, itineraryDayId, currentUser.userId()
		)).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PutMapping("/notes")
	public PlanningMutationResponse upsertNote(
		@PathVariable UUID tripId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody UpsertNoteRequest request
	) {
		return planningNoteService.upsertNote(new UpsertNoteCommand(
			tripId,
			currentUser.userId(),
			request.scopeType(),
			request.itineraryDayId(),
			request.content(),
			request.baseVersion()
		));
	}

	@DeleteMapping("/notes/{noteId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteNote(
		@PathVariable UUID tripId,
		@PathVariable UUID noteId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody DeleteNoteRequest request
	) {
		planningNoteService.deleteNote(new DeleteNoteCommand(
			tripId, noteId, currentUser.userId(), request.baseVersion()
		));
	}

	@GetMapping("/checklists")
	public List<Checklist> listChecklists(
		@PathVariable UUID tripId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@RequestParam(required = false) PlanningScopeType scopeType,
		@RequestParam(required = false) UUID itineraryDayId
	) {
		return planningChecklistService.listChecklists(new ListChecklistsQuery(
			tripId, scopeType, itineraryDayId, currentUser.userId()
		));
	}

	@PutMapping("/checklists")
	public PlanningMutationResponse upsertChecklist(
		@PathVariable UUID tripId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody UpsertChecklistRequest request
	) {
		return planningChecklistService.upsertChecklist(new UpsertChecklistCommand(
			tripId,
			currentUser.userId(),
			request.scopeType(),
			request.itineraryDayId(),
			request.title()
		));
	}

	@DeleteMapping("/checklists/{checklistId}")
	public PlanningMutationResponse deleteChecklist(
		@PathVariable UUID tripId,
		@PathVariable UUID checklistId,
		@AuthenticationPrincipal CurrentUser currentUser
	) {
		return planningChecklistService.deleteChecklist(new DeleteChecklistCommand(
			tripId, checklistId, currentUser.userId()
		));
	}

	@PostMapping("/checklists/{checklistId}/items")
	@ResponseStatus(HttpStatus.CREATED)
	public PlanningMutationResponse createChecklistItem(
		@PathVariable UUID tripId,
		@PathVariable UUID checklistId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody CreateChecklistItemRequest request
	) {
		return planningChecklistService.createItem(new CreateChecklistItemCommand(
			tripId, checklistId, currentUser.userId(),
			request.content(), request.sortOrder()
		));
	}

	@PatchMapping("/checklists/{checklistId}/items/{itemId}")
	public PlanningMutationResponse updateChecklistItem(
		@PathVariable UUID tripId,
		@PathVariable UUID checklistId,
		@PathVariable UUID itemId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody UpdateChecklistItemRequest request
	) {
		return planningChecklistService.updateItem(new UpdateChecklistItemCommand(
			tripId, checklistId, itemId, currentUser.userId(),
			request.content(), request.sortOrder()
		));
	}

	@DeleteMapping("/checklists/{checklistId}/items/{itemId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteChecklistItem(
		@PathVariable UUID tripId,
		@PathVariable UUID checklistId,
		@PathVariable UUID itemId,
		@AuthenticationPrincipal CurrentUser currentUser
	) {
		planningChecklistService.deleteItem(new DeleteChecklistItemCommand(
			tripId, checklistId, itemId, currentUser.userId()
		));
	}

	@PutMapping("/checklists/{checklistId}/items/order")
	public PlanningMutationResponse reorderChecklistItems(
		@PathVariable UUID tripId,
		@PathVariable UUID checklistId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody ReorderChecklistItemsRequest request
	) {
		return planningChecklistService.reorderItems(new ReorderChecklistItemsCommand(
			tripId, checklistId, currentUser.userId(),
			request.itemOrders()
		));
	}

	@PatchMapping("/checklists/{checklistId}/items/{itemId}/members/me")
	public PlanningMutationResponse updateMyChecklistItemStatus(
		@PathVariable UUID tripId,
		@PathVariable UUID checklistId,
		@PathVariable UUID itemId,
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody UpdateChecklistMemberStatusRequest request
	) {
		return planningChecklistService.updateMemberStatus(new UpdateChecklistMemberStatusCommand(
			tripId, checklistId, itemId, currentUser.userId(),
			request.isCompleted()
		));
	}
}
