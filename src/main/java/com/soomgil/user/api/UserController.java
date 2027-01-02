package com.soomgil.user.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.soomgil.user.application.TravelQuiz;
import com.soomgil.user.application.UserSearchService;
import com.soomgil.user.application.TravelCompanionService;
import com.soomgil.user.application.UserSettingsService;
import com.soomgil.auth.application.handler.GetCurrentUserQueryHandler;
import com.soomgil.auth.application.query.GetCurrentUserQuery;
import com.soomgil.common.api.ApiControllerSupport;
import com.soomgil.global.security.CurrentUser;
import com.soomgil.user.api.dto.PagedUserSummary;
import com.soomgil.user.api.dto.UpdateMeRequest;
import com.soomgil.user.api.dto.UpdateUserSettingsRequest;
import com.soomgil.user.api.dto.User;
import com.soomgil.user.api.dto.UserPublicProfile;
import com.soomgil.user.api.dto.UserSettings;
import com.soomgil.user.application.command.RequestAccountDeletionCommand;
import com.soomgil.user.application.command.UpdateMeCommand;
import com.soomgil.user.application.command.UpdateMySettingsCommand;
import com.soomgil.user.application.handler.GetUserPublicProfileQueryHandler;
import com.soomgil.user.application.handler.RequestAccountDeletionCommandHandler;
import com.soomgil.user.application.handler.UpdateMeCommandHandler;
import com.soomgil.user.application.query.GetUserPublicProfileQuery;
import com.soomgil.user.application.query.SearchUsersQuery;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * 사용자 도메인의 REST 엔드포인트.
 *
 * <p>{@code /me} 계열(프로필, 설정, 즉시 계정 탈퇴)과
 * {@code /users} 계열(검색, 공개 프로필)을 담당한다. 인증/토큰 발급 자체는
 * {@code AuthController}({@code /api/v1/auth/*})에서 다룬다.
 */
@Validated
@RestController
@RequestMapping("/api/v1")
@SecurityRequirement(name = "bearerAuth")
public class UserController extends ApiControllerSupport {
	private final TravelCompanionService companions;

	private final GetCurrentUserQueryHandler getCurrentUserQueryHandler;
	private final UpdateMeCommandHandler updateMeCommandHandler;
	private final RequestAccountDeletionCommandHandler requestAccountDeletionCommandHandler;
	private final UserSettingsService userSettingsService;
	private final UserSearchService userSearchService;
	private final GetUserPublicProfileQueryHandler getUserPublicProfileQueryHandler;

	public UserController(
		TravelCompanionService companions,
		GetCurrentUserQueryHandler getCurrentUserQueryHandler,
		UpdateMeCommandHandler updateMeCommandHandler,
		RequestAccountDeletionCommandHandler requestAccountDeletionCommandHandler,
		UserSettingsService userSettingsService,
		UserSearchService userSearchService,
		GetUserPublicProfileQueryHandler getUserPublicProfileQueryHandler
	) {
		this.companions = companions;
		this.getCurrentUserQueryHandler = getCurrentUserQueryHandler;
		this.updateMeCommandHandler = updateMeCommandHandler;
		this.requestAccountDeletionCommandHandler = requestAccountDeletionCommandHandler;
		this.userSettingsService = userSettingsService;
		this.userSearchService = userSearchService;
		this.getUserPublicProfileQueryHandler = getUserPublicProfileQueryHandler;
	}

	/**
	 * @param code 마지막으로 완료한 여행 유형. 미검사 시 null이다.
	 * @param quiz 답과 MBTI를 포함한 검사 상세 결과. 유형만 저장된 계정은 null이다.
	 */
	public record TravelResult(String code, JsonNode quiz) {}

	/**
	 * @param code 여행 검사에서 정해진 네 가지 유형 중 하나
	 * @param quiz 검사에서 고른 답. 유형만 저장할 때는 생략한다.
	 */
	public record TravelChoice(
		@NotNull @Pattern(regexp = "REST|SNAP|TREK|BITE") String code,
		TravelQuiz.Submission quiz
	) {}

	/** 국내 17개 시도 중 사용자가 방문 여부를 직접 변경한 지역과 변경 후 상태. */
	public record Footprint(
		@NotNull @Pattern(regexp = "busan|daegu|daejeon|gangwon|gwangju|gyeonggi|incheon|jeju|sejong|seoul|ulsan|(north|south)-(chungcheong|gyeongsang|jeolla)") String region,
		@NotNull Boolean visited
	) {}

	@GetMapping("/me/footprints")
	public List<String> footprints(@AuthenticationPrincipal CurrentUser user) {
		return companions.footprints(user.userId());
	}

	@PatchMapping("/me/footprints")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void markVisited(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody Footprint body) {
		companions.markVisited(user.userId(), body.region(), body.visited());
	}

	@GetMapping("/me/travel-type")
	public TravelResult travelType(@AuthenticationPrincipal CurrentUser user) {
		return new TravelResult(companions.get(user.userId()), companions.quiz(user.userId()));
	}

	@PatchMapping("/me/travel-type")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changeTravelType(@AuthenticationPrincipal CurrentUser user, @Valid @RequestBody TravelChoice choice) {
		if (choice.quiz() == null) {
			companions.save(user.userId(), choice.code());
		}
		else {
			companions.saveQuiz(user.userId(), choice.code(), choice.quiz());
		}
	}

	@DeleteMapping("/me/profile-image")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void resetPhoto(@AuthenticationPrincipal CurrentUser user) {
		companions.resetPhoto(user.userId());
	}

	@GetMapping("/me")
	public User getMe(@AuthenticationPrincipal CurrentUser currentUser) {
		return getCurrentUserQueryHandler.handle(new GetCurrentUserQuery(currentUser.userId()));
	}

	@PatchMapping("/me")
	public User updateMe(
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody UpdateMeRequest request
	) {
		return updateMeCommandHandler.handle(new UpdateMeCommand(
			currentUser.userId(),
			request.displayName(),
			request.profileMediaFileId(),
			request.bio(),
			request.profileVisibility()
		));
	}

	@DeleteMapping("/me")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteMe(@AuthenticationPrincipal CurrentUser currentUser) {
		requestAccountDeletionCommandHandler.handle(
			new RequestAccountDeletionCommand(currentUser.userId())
		);
	}

	@GetMapping("/me/settings")
	public UserSettings getMySettings(@AuthenticationPrincipal CurrentUser currentUser) {
		return userSettingsService.getMySettings(currentUser.userId());
	}

	@PatchMapping("/me/settings")
	public UserSettings updateMySettings(
		@AuthenticationPrincipal CurrentUser currentUser,
		@Valid @RequestBody UpdateUserSettingsRequest request
	) {
		return userSettingsService.updateMySettings(new UpdateMySettingsCommand(
			currentUser.userId(),
			request.displayLanguage(),
			request.timezone(),
			request.marketingEmailOptIn(),
			request.tripInviteEmailOptIn()
		));
	}

	@GetMapping("/users")
	public PagedUserSummary searchUsers(
		@AuthenticationPrincipal CurrentUser currentUser,
		@RequestParam(name = "q", required = false) String query,
		@RequestParam(defaultValue = "0") int page,
		@RequestParam(defaultValue = "20") int size
	) {
		return userSearchService.search(new SearchUsersQuery(query, page, size));
	}

	@GetMapping("/users/{userId}")
	public UserPublicProfile getUserProfile(
		@AuthenticationPrincipal CurrentUser currentUser,
		@PathVariable UUID userId
	) {
		return getUserPublicProfileQueryHandler.handle(
			new GetUserPublicProfileQuery(currentUser == null ? null : currentUser.userId(), userId)
		);
	}
}
