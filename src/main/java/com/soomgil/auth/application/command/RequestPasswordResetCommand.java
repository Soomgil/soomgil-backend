package com.soomgil.auth.application.command;

/**
 * 비밀번호 재설정 요청 (이메일 발송).
 *
 * @param email 사용자 이메일
 */
public record RequestPasswordResetCommand(String email) {
}
