package com.soomgil.auth.application.service;

import com.soomgil.auth.application.command.LogoutCommand;
import com.soomgil.auth.domain.model.UserSession;
import com.soomgil.auth.infrastructure.persistence.UserSessionMapper;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 사용자가 로그아웃할 때 세션을 폐기한다. */
@Service
public class AuthSessionService {

	private final UserSessionMapper userSessionMapper;
	private final AuthTokenService authTokenService;

	public AuthSessionService(
		UserSessionMapper userSessionMapper,
		AuthTokenService authTokenService
	) {
		this.userSessionMapper = userSessionMapper;
		this.authTokenService = authTokenService;
	}

	/**
	 * 로그아웃을 처리한다.
	 *
	 * <p>allDevices=true면 사용자의 모든 활성 세션을 revoke한다.
	 * 아니면 refreshToken에 해당하는 세션만 revoke한다.
	 */
	@Transactional
	public void logout(LogoutCommand command) {
		if (command.allDevices()) {
			userSessionMapper.revokeAllForUser(command.userId(), Instant.now(), "USER_LOGOUT_ALL");
			return;
		}

		if (command.refreshToken() == null || command.refreshToken().isBlank()) {
			return;
		}

		String hash = authTokenService.hashRefreshToken(command.refreshToken());
		userSessionMapper.findByRefreshTokenHash(hash)
			.ifPresent(session -> userSessionMapper.revoke(session.id(), Instant.now(), "USER_LOGOUT"));
	}
}
