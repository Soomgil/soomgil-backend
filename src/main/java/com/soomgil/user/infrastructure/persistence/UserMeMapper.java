package com.soomgil.user.infrastructure.persistence;

import com.soomgil.user.domain.model.UserProfileRecord;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Delete;
import java.util.Optional;
import java.util.UUID;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * {@code auth.user_profiles} 테이블에서 프로필을 읽고 갱신하는 MyBatis mapper.
 *
 * <p>{@code PATCH /me} 흐름에서 사용한다. 회원가입 시 기본 row를 생성하는 insert 책임은
 * {@code auth.UserProfileMapper}에 그대로 둔다.
 */
@Mapper
public interface UserMeMapper {

	@Select("SELECT region FROM auth.user_footprints WHERE user_id = #{id} ORDER BY recorded_at DESC, region")
	List<String> footprints(@Param("id") UUID id);

	@Insert("INSERT INTO auth.user_footprints(user_id, region) VALUES(#{id}, #{region}) ON DUPLICATE KEY UPDATE region = region")
	void addFootprint(@Param("id") UUID id, @Param("region") String region);

	@Delete("DELETE FROM auth.user_footprints WHERE user_id = #{id} AND region = #{region}")
	void removeFootprint(@Param("id") UUID id, @Param("region") String region);

	/** 로그인한 회원이 마지막으로 완료한 여행 검사 결과. 미검사 시 null이다. */
	@Select("SELECT travel_type FROM auth.user_profiles WHERE user_id = #{userId}")
	String travelType(@Param("userId") UUID userId);

	/** 여행 유형만 저장한다. 이전 답이 새 유형과 어긋나지 않게 검사 상세 결과는 비운다. */
	@Update("UPDATE auth.user_profiles SET travel_type = #{code}, travel_quiz = NULL, updated_at = NOW(6) WHERE user_id = #{userId}")
	int saveTravelType(@Param("userId") UUID userId, @Param("code") String code);

	/** 본인만 볼 수 있는 검사 상세 결과 JSON. 유형만 저장된 계정은 null이다. */
	@Select("SELECT travel_quiz FROM auth.user_profiles WHERE user_id = #{userId}")
	String travelQuiz(@Param("userId") UUID userId);

	/** 여행 유형과 검사 상세 결과를 함께 저장한다. */
	@Update("""
		UPDATE auth.user_profiles SET travel_type = #{code}, travel_quiz = CAST(#{quizJson} AS JSON), updated_at = NOW(6)
		WHERE user_id = #{userId}
		""")
	int saveTravelQuiz(@Param("userId") UUID userId, @Param("code") String code, @Param("quizJson") String quizJson);

	/** 원본 파일은 삭제하지 않고 프로필 사진 연결만 해제한다. */
	@Update("""
		UPDATE auth.user_profiles SET profile_image_url = NULL, profile_media_file_id = NULL, updated_at = NOW(6)
		WHERE user_id = #{userId}
		""")
	int resetPhoto(@Param("userId") UUID userId);

	/**
	 * 사용자 식별자로 전체 프로필 row를 조회한다.
	 *
	 * @param userId 사용자 식별자
	 * @return 프로필 row. 없으면 empty
	 */
	@Select("""
		SELECT user_id, display_name, profile_image_url, profile_media_file_id, bio, profile_visibility
		FROM auth.user_profiles
		WHERE user_id = #{userId}
		""")
	Optional<UserProfileRecord> findFull(@Param("userId") UUID userId);

	/**
	 * 전체 프로필 row를 갱신한다. {@code null} 필드는 {@code NULL}로 덮어쓴다.
	 *
	 * <p>handler는 {@link #findFull}로 현재 값을 읽은 뒤 command의 {@code null}이 아닌 필드를
	 * merge하여 호출한다. {@code profile_image_url}은 media 모듈 연동 전까지는
	 * {@code profile_media_file_id}로부터 파생하지 않고 그대로 둔다.
	 *
	 * @param userId 사용자 식별자
	 * @param displayName 표시 이름
	 * @param profileMediaFileId 프로필 미디어 파일 식별자
	 * @param bio 자기소개
	 * @param profileVisibility 프로필 공개 범위 문자열({@code PUBLIC} 또는 {@code PRIVATE})
	 * @return 갱신된 행 수. 정상 흐름에서 1
	 */
	@Update("""
		UPDATE auth.user_profiles
		SET display_name = #{displayName},
		    profile_image_url = #{profileImageUrl},
		    profile_media_file_id = #{profileMediaFileId},
		    bio = #{bio},
		    profile_visibility = #{profileVisibility},
		    updated_at = NOW(6)
		WHERE user_id = #{userId}
		""")
	int update(@Param("userId") UUID userId,
		@Param("displayName") String displayName,
		@Param("profileImageUrl") String profileImageUrl,
		@Param("profileMediaFileId") UUID profileMediaFileId,
		@Param("bio") String bio,
		@Param("profileVisibility") String profileVisibility);

	/**
	 * {@link UserProfileRecord}의 필드를 풀어서 {@link #update}에 전달하는 편의 메서드.
	 *
	 * @param record 갱신할 프로필 값
	 * @return 갱신된 행 수
	 */
	default int updateRecord(UserProfileRecord record) {
		return update(
			record.userId(),
			record.displayName(),
			record.profileImageUrl(),
			record.profileMediaFileId(),
			record.bio(),
			record.profileVisibility() == null ? null : record.profileVisibility().name()
		);
	}
}
