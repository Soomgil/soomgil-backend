package com.soomgil.preference.application.command.handler;

import com.soomgil.global.security.CurrentUserProvider;
import com.soomgil.preference.application.command.dto.RecordPlaceViewCommand;
import com.soomgil.preference.infrastructure.persistence.mapper.PreferenceSwipeReactionMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 현재 사용자가 본 장소와 마지막으로 본 시각을 남긴다.
 *
 * <p>좋고 싫음을 뜻하지 않으므로 반응, 이벤트 로그, 취향 점수는 바꾸지 않는다.
 */
@Service
public class RecordPlaceViewHandler implements RecordPlaceViewCommandHandler {

	private final ObjectProvider<CurrentUserProvider> currentUserProvider;
	private final PreferenceSwipeReactionMapper mapper;

	public RecordPlaceViewHandler(
		ObjectProvider<CurrentUserProvider> currentUserProvider,
		PreferenceSwipeReactionMapper mapper
	) {
		this.currentUserProvider = currentUserProvider;
		this.mapper = mapper;
	}

	@Override
	@Transactional
	public void handle(RecordPlaceViewCommand command) {
		CurrentUserProvider provider = currentUserProvider.getIfAvailable();
		if (provider == null) {
			throw new IllegalStateException("CurrentUserProvider is required to record place views.");
		}
		mapper.upsertPlaceView(
			provider.currentUserId().toString(),
			command.provider().name(),
			command.externalPlaceId()
		);
	}
}
