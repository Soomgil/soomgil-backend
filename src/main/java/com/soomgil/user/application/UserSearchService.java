package com.soomgil.user.application;

import com.soomgil.common.api.dto.PageMeta;
import com.soomgil.search.api.dto.UserSearchResult;
import com.soomgil.social.infrastructure.persistence.UserFollowMapper;
import com.soomgil.user.api.dto.PagedUserSummary;
import com.soomgil.user.api.dto.UserSummary;
import com.soomgil.user.application.query.SearchUsersQuery;
import com.soomgil.user.domain.model.UserSummaryRecord;
import com.soomgil.user.infrastructure.persistence.UserSearchMapper;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공개 프로필 검색과 통합 검색의 사용자 결과를 조회한다.
 *
 * <p>display_name 키워드로 공개 사용자를 찾고,
 * UserFollowMapper로 팔로워 수를 덧붙인 뒤 팔로워 수 내림차순 정렬한다.
 */
@Service
public class UserSearchService {

	private static final int MAX_SIZE = 100;
	private static final int DEFAULT_SIZE = 20;

	private final UserSearchMapper userSearchMapper;
	private final UserFollowMapper userFollowMapper;

	public UserSearchService(UserSearchMapper userSearchMapper, UserFollowMapper userFollowMapper) {
		this.userSearchMapper = userSearchMapper;
		this.userFollowMapper = userFollowMapper;
	}

	@Transactional(readOnly = true)
	public List<UserSearchResult> searchWithFollowerCount(String q, int size) {
		var paged = search(new SearchUsersQuery(q, 0, size));
		return paged.items().stream()
			.map(user -> new UserSearchResult(
				user.id(),
				user.displayName(),
				user.profileImageUrl(),
				userFollowMapper.countFollowers(user.id())
			))
			.sorted(Comparator.comparingLong(UserSearchResult::followerCount).reversed())
			.toList();
	}

	/** 공개 프로필을 이름으로 검색해 페이징한다. */
	@Transactional(readOnly = true)
	public PagedUserSummary search(SearchUsersQuery query) {
		int size = sanitizeSize(query.size());
		int page = Math.max(0, query.page());
		int offset = page * size;

		String q = (query.query() == null || query.query().isBlank()) ? null : query.query();

		List<UserSummaryRecord> rows = userSearchMapper.search(q, size, offset);
		long total = userSearchMapper.count(q);

		List<UserSummary> items = rows.stream()
			.map(r -> new UserSummary(r.userId(), r.displayName(), toUri(r.profileImageUrl())))
			.toList();

		int totalPages = size == 0 ? 0 : (int) Math.ceil((double) total / size);
		PageMeta pageMeta = new PageMeta(page, size, total, totalPages, List.of());

		return new PagedUserSummary(items, pageMeta);
	}

	private int sanitizeSize(int size) {
		if (size <= 0) {
			return DEFAULT_SIZE;
		}
		return Math.min(size, MAX_SIZE);
	}

	private URI toUri(String value) {
		return value == null || value.isBlank() ? null : URI.create(value);
	}
}
