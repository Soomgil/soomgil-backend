package com.soomgil.community.application.command;

import java.util.UUID;

/**
 * 게시글 좋아요 취소 요청.
 *
 * @param postId 게시글 식별자
 * @param actorUserId 요청자
 */
public record UnlikePostCommand(
	UUID postId,
	UUID actorUserId
) {
}
