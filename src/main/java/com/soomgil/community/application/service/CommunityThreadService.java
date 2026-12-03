package com.soomgil.community.application.service;

import com.soomgil.common.api.dto.PageMeta;
import com.soomgil.community.api.dto.CommunityThread;
import com.soomgil.community.api.dto.CommunityThreadReactionSummary;
import com.soomgil.community.api.dto.PagedCommunityThread;
import com.soomgil.community.application.command.DeleteCommunityThreadCommand;
import com.soomgil.community.application.command.LikeCommunityThreadCommand;
import com.soomgil.community.application.command.UnlikeCommunityThreadCommand;
import com.soomgil.community.application.query.GetCommunityThreadQuery;
import com.soomgil.community.application.query.ListCommunityThreadsQuery;
import com.soomgil.community.domain.model.CommunityException;
import com.soomgil.community.domain.model.CommunityThreadRecord;
import com.soomgil.community.infrastructure.persistence.mapper.CommunityThreadMapper;
import com.soomgil.community.infrastructure.persistence.mapper.ThreadLikeMapper;
import com.soomgil.global.error.ErrorCode;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 커뮤니티 쓰레드 조회와 반응, 삭제를 처리한다. */
@Service
public class CommunityThreadService {

	private static final int DEFAULT_SIZE = 20;
	private static final int MAX_SIZE = 100;
	private static final List<String> FIXED_SORT = List.of("createdAt,desc", "id,desc");

	private final CommunityThreadMapper threadMapper;
	private final CommunityThreadAssembler assembler;
	private final ThreadLikeMapper threadLikeMapper;

	public CommunityThreadService(
		CommunityThreadMapper threadMapper,
		CommunityThreadAssembler assembler,
		ThreadLikeMapper threadLikeMapper
	) {
		this.threadMapper = threadMapper;
		this.assembler = assembler;
		this.threadLikeMapper = threadLikeMapper;
	}

	/**
	 * {@link ListCommunityThreadsQuery}를 처리해 공개 피드를 조회한다.
	 *
	 * <p>공개 API이므로 인증을 요구하지 않는다. 삭제/숨김 쓰레드는 mapper 단계에서 제외되며 정렬은
	 * {@code createdAt desc, id desc}로 고정한다. {@code page}는 0부터 시작하고 {@code size}는
	 * 1~100 범위로 보정한다.
	 */
	@Transactional(readOnly = true)
	public PagedCommunityThread listThreads(ListCommunityThreadsQuery query) {
		int page = Math.max(query.page(), 0);
		int size = normalizeSize(query.size());
		int offset = page * size;

		List<CommunityThread> items = threadMapper
			.findFeed(query.authorId(), normalizeQuery(query.query()), offset, size)
			.stream()
			.map(record -> assembler.toThread(record, query.viewerUserId()))
			.toList();
		long totalElements = threadMapper.countFeed(query.authorId(), normalizeQuery(query.query()));
		int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);

		return new PagedCommunityThread(
			items,
			new PageMeta(page, size, totalElements, totalPages, FIXED_SORT)
		);
	}

	private int normalizeSize(int size) {
		if (size < 1) {
			return DEFAULT_SIZE;
		}
		return Math.min(size, MAX_SIZE);
	}

	private String normalizeQuery(String value) {
		if (value == null) {
			return null;
		}
		String normalized = value.strip();
		return normalized.isEmpty() ? null : normalized;
	}

	/**
	 * {@link GetCommunityThreadQuery}를 처리해 쓰레드 단건을 조회한다.
	 *
	 * <p>공개 조회이므로 인증을 요구하지 않는다. 삭제되거나 숨김 처리된 쓰레드는 존재 여부를 은닉하기 위해
	 * {@code THREAD_NOT_FOUND}로 응답한다. 작성자 본인이라도 삭제한 쓰레드는 다시 조회되지 않는다.
	 */
	@Transactional(readOnly = true)
	public CommunityThread getThread(GetCommunityThreadQuery query) {
		CommunityThreadRecord thread = threadMapper.findById(query.threadId())
			.filter(CommunityThreadRecord::isPubliclyReadable)
			.orElseThrow(() -> new CommunityException(ErrorCode.THREAD_NOT_FOUND));
		return assembler.toThread(thread, query.viewerUserId());
	}

	/**
	 * {@link DeleteCommunityThreadCommand}를 처리해 쓰레드를 soft delete한다.
	 *
	 * <p>작성자만 삭제할 수 있다. 삭제 후에도 답글과 좋아요 row는 남지만 본문은 응답에서 사라지고
	 * 공개 피드에서도 제외된다.
	 */
	@Transactional
	public Void deleteThread(DeleteCommunityThreadCommand command) {
		CommunityThreadRecord thread = threadMapper.findById(command.threadId())
			.filter(record -> !record.isDeleted())
			.orElseThrow(() -> new CommunityException(ErrorCode.THREAD_NOT_FOUND));
		if (!thread.isAuthoredBy(command.actorUserId())) {
			throw new CommunityException(ErrorCode.THREAD_AUTHOR_REQUIRED);
		}

		threadMapper.softDelete(command.threadId(), command.actorUserId(), Instant.now());
		return null;
	}

	/**
	 * {@link LikeCommunityThreadCommand}를 처리해 쓰레드에 좋아요를 남긴다.
	 *
	 * <p>좋아요 테이블의 복합 PK와 ON CONFLICT DO NOTHING 덕분에 같은 요청을 반복해도 결과가 같다.
	 * 삭제되거나 숨김 처리된 쓰레드에는 좋아요를 남길 수 없고 {@code THREAD_NOT_FOUND}로 응답한다.
	 */
	@Transactional
	public CommunityThreadReactionSummary likeThread(LikeCommunityThreadCommand command) {
		threadMapper.findById(command.threadId())
			.filter(CommunityThreadRecord::isPubliclyReadable)
			.orElseThrow(() -> new CommunityException(ErrorCode.THREAD_NOT_FOUND));

		threadLikeMapper.insertIfAbsent(command.threadId(), command.actorUserId(), Instant.now());
		return new CommunityThreadReactionSummary(
			command.threadId(),
			true,
			threadLikeMapper.countByThreadId(command.threadId())
		);
	}

	/**
	 * {@link UnlikeCommunityThreadCommand}를 처리해 쓰레드 좋아요를 취소한다.
	 *
	 * <p>좋아요가 없는 상태에서 호출해도 실패하지 않는 멱등 연산이며 항상 {@code liked=false}를 반환한다.
	 */
	@Transactional
	public CommunityThreadReactionSummary unlikeThread(UnlikeCommunityThreadCommand command) {
		threadMapper.findById(command.threadId())
			.filter(CommunityThreadRecord::isPubliclyReadable)
			.orElseThrow(() -> new CommunityException(ErrorCode.THREAD_NOT_FOUND));

		threadLikeMapper.delete(command.threadId(), command.actorUserId());
		return new CommunityThreadReactionSummary(
			command.threadId(),
			false,
			threadLikeMapper.countByThreadId(command.threadId())
		);
	}
}
