package com.soomgil.preference.infrastructure.persistence.mapper;

import com.soomgil.preference.infrastructure.persistence.row.SwipeFeedPlaceKindRow;
import com.soomgil.preference.infrastructure.persistence.row.SwipeFeedReactionRow;
import com.soomgil.preference.infrastructure.persistence.row.SwipeFeedTagRow;
import com.soomgil.preference.infrastructure.persistence.row.SwipeFeedTagStateRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * preference 스와이프 feed SQL mapper.
 */
@Mapper
public interface PreferenceSwipeFeedMapper {

	List<String> findReactedPlaceIds(@Param("userId") String userId);

	/** 반응 없이 넘긴 장소를 최근에 본 순서로 반환한다. */
	List<String> findSeenPlaceIds(@Param("userId") String userId, @Param("limit") int limit);

	List<SwipeFeedReactionRow> findReactions(
		@Param("userId") String userId,
		@Param("externalPlaceIds") List<String> externalPlaceIds
	);

	/** 확정 태그가 있는 장소만 반환한다. 대표 태그는 분위기 태그를 제외하고 순위가 가장 높은 태그다. */
	List<SwipeFeedPlaceKindRow> findPlaceKinds(@Param("externalPlaceIds") List<String> externalPlaceIds);

	List<SwipeFeedTagRow> findTags(@Param("externalPlaceIds") List<String> externalPlaceIds);

	List<SwipeFeedTagStateRow> findTagStates(@Param("externalPlaceIds") List<String> externalPlaceIds);
}
