package com.soomgil.auth.application.command;

/**
 * refresh token으로 access token 재발급 요청.
 *
 * @param refreshToken raw refresh token
 */
public record RefreshCommand(
	String refreshToken
) {
}
