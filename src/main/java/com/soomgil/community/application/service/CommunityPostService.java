package com.soomgil.community.application.service;

import com.soomgil.common.api.dto.PageMeta;
import com.soomgil.common.cqrs.NoResult;
import com.soomgil.community.api.dto.CommunityPostDetail;
import com.soomgil.community.api.dto.CommunityPostReactionSummary;
import com.soomgil.community.api.dto.CommunityPostSummary;
import com.soomgil.community.api.dto.PagedCommunityPostSummary;
import com.soomgil.community.application.command.CreateCommunityPostCommand;
import com.soomgil.community.application.command.DeleteCommunityPostCommand;
import com.soomgil.community.application.command.LikePostCommand;
import com.soomgil.community.application.command.UnlikePostCommand;
import com.soomgil.community.application.command.UpdateCommunityPostCommand;
import com.soomgil.community.application.handler.CreateCommunityPostCommandHandler;
import com.soomgil.community.application.handler.UpdateCommunityPostCommandHandler;
import com.soomgil.community.application.query.GetCommunityPostQuery;
import com.soomgil.community.application.query.ListCommunityPostsQuery;
import com.soomgil.community.domain.model.CommunityException;
import com.soomgil.community.domain.model.CommunityPostRecord;
import com.soomgil.community.infrastructure.persistence.mapper.CommunityPostMapper;
import com.soomgil.community.infrastructure.persistence.mapper.PostLikeMapper;
import com.soomgil.global.cache.InvalidatesMyPageCache;
import com.soomgil.global.cache.MyPageCached;
import com.soomgil.global.error.ErrorCode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 커뮤니티 게시글의 조회와 발행, 변경을 처리한다. */
@Service
public class CommunityPostService {

	private static final int MAX_SIZE = 100;
	private static final int DEFAULT_SIZE = 20;

	private final CommunityPostMapper postMapper;
	private final CommunityPostAssembler assembler;
	private final ShareTokenService shareTokenService;
	private final PostLikeMapper postLikeMapper;
	private final CreateCommunityPostCommandHandler createCommunityPostCommandHandler;
	private final UpdateCommunityPostCommandHandler updateCommunityPostCommandHandler;

	public CommunityPostService(
		CommunityPostMapper postMapper,
		CommunityPostAssembler assembler,
		ShareTokenService shareTokenService,
		PostLikeMapper postLikeMapper,
		CreateCommunityPostCommandHandler createCommunityPostCommandHandler,
		UpdateCommunityPostCommandHandler updateCommunityPostCommandHandler
	) {
		this.postMapper = postMapper;
		this.assembler = assembler;
		this.shareTokenService = shareTokenService;
		this.postLikeMapper = postLikeMapper;
		this.createCommunityPostCommandHandler = createCommunityPostCommandHandler;
		this.updateCommunityPostCommandHandler = updateCommunityPostCommandHandler;
	}

	/**
	 * 커뮤니티 게시글 목록을 조회한다.
	 *
	 * <p>{@code publisherUserId}가 지정되면 해당 사용자가 발행한 게시글을,
	 * 지정되지 않으면 공개 feed(visibility=PUBLIC, moderation=VISIBLE)를 반환한다.
	 * MVP에서는 해시태그/검색어 필터를 지원하지 않는다.
	 */
	@Transactional(readOnly = true)
	@MyPageCached("stories")
	public PagedCommunityPostSummary listPosts(ListCommunityPostsQuery query) {
		int size = sanitizeSize(query.size());
		int page = Math.max(0, query.page());
		int offset = page * size;

		List<CommunityPostRecord> rows;
		long total;
		if (query.publisherUserId() != null) {
			rows = postMapper.findByPublisher(query.publisherUserId(), offset, size);
			total = postMapper.countByPublisher(query.publisherUserId());
		} else {
			rows = postMapper.findPublicFeed(offset, size);
			total = postMapper.countPublicFeed();
		}

		List<CommunityPostSummary> items = rows.stream()
			.map(post -> assembler.toSummary(post, query.viewerUserId()))
			.toList();

		int totalPages = size == 0 ? 0 : (int) Math.ceil((double) total / size);
		PageMeta pageMeta = new PageMeta(page, size, total, totalPages, List.of());

		return new PagedCommunityPostSummary(items, pageMeta);
	}

	private int sanitizeSize(int size) {
		if (size <= 0) {
			return DEFAULT_SIZE;
		}
		return Math.min(size, MAX_SIZE);
	}

	/**
	 * 커뮤니티 게시글 상세를 조회한다.
	 *
	 * <p>접근 권한 규칙:
	 * <ul>
	 *   <li>삭제된 게시글 — 발행자 본인만 조회 가능, 그 외에는 POST_NOT_FOUND</li>
	 *   <li>PUBLIC + VISIBLE — 누구나 조회 가능</li>
	 *   <li>UNLISTED 또는 모더레이션 비노출 — 발행자 본인, 또는 유효한 share token 소지자만</li>
	 * </ul>
	 * <p>UNLISTED 게시글에 token 없이 접근하면 존재를 숨기기 위해 POST_NOT_FOUND,
	 * token이 제공됐지만 invalid하면 INVALID_SHARE_TOKEN을 반환한다.
	 */
	@Transactional(readOnly = true)
	public CommunityPostDetail getPost(GetCommunityPostQuery query) {
		CommunityPostRecord post = postMapper.findById(query.postId())
			.orElseThrow(() -> new CommunityException(ErrorCode.POST_NOT_FOUND));

		UUID viewer = query.viewerUserId();
		boolean isPublisher = post.isPublishedBy(viewer);

		if (post.isDeleted() && !isPublisher) {
			throw new CommunityException(ErrorCode.POST_NOT_FOUND);
		}

		if (!isPublisher && !post.isPubliclyVisible()) {
			if (!post.hasShareToken()) {
				throw new CommunityException(ErrorCode.POST_NOT_FOUND);
			}
			if (query.shareToken() == null || query.shareToken().isBlank()) {
				throw new CommunityException(ErrorCode.POST_NOT_FOUND);
			}
			String providedHash = shareTokenService.hash(query.shareToken());
			if (!providedHash.equals(post.shareTokenHash())) {
				throw new CommunityException(ErrorCode.INVALID_SHARE_TOKEN);
			}
		}

		return assembler.toDetail(post, viewer, null, true);
	}

	/**
	 * 커뮤니티 게시글을 soft delete한다.
	 *
	 * <p>발행자 본인만 삭제할 수 있다. moderator/admin 권한은 Phase 3 모더레이션에서 추가한다.
	 * 이미 삭제된 게시글은 idempotent하게 처리한다.
	 */
	@Transactional
	@InvalidatesMyPageCache({"stories"})
	public NoResult deletePost(DeleteCommunityPostCommand command) {
		CommunityPostRecord post = postMapper.findById(command.postId())
			.orElseThrow(() -> new CommunityException(ErrorCode.POST_NOT_FOUND));

		if (post.isDeleted()) {
			return NoResult.INSTANCE;
		}

		if (!post.isPublishedBy(command.actorUserId())) {
			throw new CommunityException(ErrorCode.POST_AUTHOR_REQUIRED);
		}

		postMapper.softDelete(command.postId(), command.reason(), Instant.now());
		return NoResult.INSTANCE;
	}

	/**
	 * 게시글에 좋아요를 표시한다.
	 *
	 * <p>이미 좋아요한 경우 idempotent하게 처리된다(ON CONFLICT DO NOTHING).
	 */
	@Transactional
	@InvalidatesMyPageCache({"stories"})
	public CommunityPostReactionSummary likePost(LikePostCommand command) {
		CommunityPostRecord post = postMapper.findById(command.postId())
			.filter(p -> !p.isDeleted())
			.orElseThrow(() -> new CommunityException(ErrorCode.POST_NOT_FOUND));

		postLikeMapper.insertOrIgnore(command.postId(), command.actorUserId(), Instant.now());
		int likeCount = postLikeMapper.countByPostId(post.id());

		return new CommunityPostReactionSummary(post.id(), true, likeCount);
	}

	/**
	 * 게시글 좋아요를 취소한다.
	 *
	 * <p>좋아요하지 않은 상태에서 호출해도 에러 없이 처리된다(idempotent).
	 */
	@Transactional
	@InvalidatesMyPageCache({"stories"})
	public CommunityPostReactionSummary unlikePost(UnlikePostCommand command) {
		CommunityPostRecord post = postMapper.findById(command.postId())
			.filter(p -> !p.isDeleted())
			.orElseThrow(() -> new CommunityException(ErrorCode.POST_NOT_FOUND));

		postLikeMapper.delete(command.postId(), command.actorUserId());
		int likeCount = postLikeMapper.countByPostId(post.id());

		return new CommunityPostReactionSummary(post.id(), false, likeCount);
	}

	public CommunityPostDetail createPost(CreateCommunityPostCommand command) {
		return createCommunityPostCommandHandler.handle(command);
	}

	public CommunityPostDetail updatePost(UpdateCommunityPostCommand command) {
		return updateCommunityPostCommandHandler.handle(command);
	}
}
