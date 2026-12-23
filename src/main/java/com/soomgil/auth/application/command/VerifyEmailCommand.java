package com.soomgil.auth.application.command;

/**
 * 이메일 인증 확인 요청.
 *
 * @param token 인증 토큰 (raw)
 */
public record VerifyEmailCommand(String token) {
}
