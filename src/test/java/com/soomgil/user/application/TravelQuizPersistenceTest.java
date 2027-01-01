package com.soomgil.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.soomgil.TestcontainersConfiguration;
import com.soomgil.user.domain.model.UserException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** 실제 MySQL에 검사 상세 결과를 저장하고 다시 읽는다. */
@SpringBootTest
@Transactional
@Import(TestcontainersConfiguration.class)
class TravelQuizPersistenceTest {

	private static final List<String> ANSWERS = Collections.nCopies(12, "d");

	@Autowired
	private TravelCompanionService companions;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void restoresTheWholeResultAndClearsItWhenOnlyTheTypeIsSaved() {
		UUID user = UUID.randomUUID();
		jdbc.update("INSERT INTO auth.users(id) VALUES (?)", user);
		jdbc.update("INSERT INTO auth.user_profiles(user_id, display_name, bio) VALUES (?, '민지', '안녕하세요')", user);
		assertThat(companions.get(user)).isNull();
		assertThat(companions.quiz(user)).isNull();

		companions.saveQuiz(user, "REST", new TravelQuiz.Submission("5.0.0", "ISTJ", ANSWERS));

		var quiz = companions.quiz(user);
		assertThat(companions.get(user)).isEqualTo("REST");
		assertThat(quiz.get("version").asText()).isEqualTo("5.0.0");
		assertThat(quiz.get("mbti").asText()).isEqualTo("ISTJ");
		assertThat(quiz.get("primary").asText()).isEqualTo("REST");
		assertThat(quiz.get("answers")).extracting(JsonNode::asText).containsExactlyElementsOf(ANSWERS);
		assertThat(jdbc.queryForObject("SELECT bio FROM auth.user_profiles WHERE user_id = ?", String.class, user))
			.isEqualTo("안녕하세요");

		companions.save(user, "TREK");
		assertThat(companions.get(user)).isEqualTo("TREK");
		assertThat(companions.quiz(user)).isNull();
	}

	@Test
	void rejectsAnAccountWithoutAProfile() {
		assertThatThrownBy(() -> companions.saveQuiz(UUID.randomUUID(), "REST",
			new TravelQuiz.Submission("5.0.0", "ISTJ", ANSWERS))).isInstanceOf(UserException.class);
	}
}
