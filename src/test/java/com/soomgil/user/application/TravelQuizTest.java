package com.soomgil.user.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.soomgil.user.domain.model.UserException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TravelQuizTest {

	private static final String TIE = "bddbbdbdbbdd";

	private static TravelQuiz.Submission input(String version, String mbti, String answers) {
		return new TravelQuiz.Submission(version, mbti, List.of(answers.split("")));
	}

	@Test
	void computesScoresAndPreservesTieChoice() {
		var saved = TravelQuiz.decode(TravelQuiz.encode("REST", input("5.0.0", "ISTJ", TIE)));

		assertThat(saved.get("primary").asText()).isEqualTo("REST");
		assertThat(saved.get("secondary")).extracting(JsonNode::asText).containsExactly("BITE");
		assertThat(saved.at("/scores/REST").asInt()).isEqualTo(19);
		assertThat(saved.at("/scores/BITE").asInt()).isEqualTo(19);
		assertThat(saved.at("/scores/TREK").asInt()).isEqualTo(2);
		assertThat(saved.at("/scores/SNAP").asInt()).isEqualTo(1);
	}

	@ParameterizedTest
	@CsvSource({
		"SNAP, 5.0.0, ISTJ, bddbbdbdbbdd",
		"REST, 4.0.0, ISTJ, bddbbdbdbbdd",
		"REST, 5.0.0, ABCD, bddbbdbdbbdd",
		"REST, 5.0.0, ISTJ, ddd",
		"REST, 5.0.0, ISTJ, dddddddddddx",
	})
	void rejectsAnswersThatDoNotMatchTheSpec(String code, String version, String mbti, String answers) {
		assertThatThrownBy(() -> TravelQuiz.encode(code, input(version, mbti, answers))).isInstanceOf(UserException.class);
	}

	@Test
	void readsAnAccountWithoutDetails() {
		assertThat(TravelQuiz.decode(null)).isNull();
	}
}
