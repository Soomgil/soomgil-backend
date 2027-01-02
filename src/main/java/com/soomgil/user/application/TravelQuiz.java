package com.soomgil.user.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.user.domain.model.UserException;
import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 여행 성향 검사 v5의 답을 검증하고 서버의 배점표로 결과를 다시 계산한다. */
public final class TravelQuiz {

	private static final ObjectMapper JSON = new ObjectMapper();
	private static final JsonNode SPEC = load();

	private TravelQuiz() {
	}

	/**
	 * 클라이언트가 제출한 검사 답.
	 *
	 * @param version 문항 버전. 서버의 배점표와 같아야 한다
	 * @param mbti 사용자가 직접 고른 MBTI 네 글자. 여행 유형 계산에는 쓰지 않는다
	 * @param answers 문항 순서대로 고른 보기 ID
	 */
	public record Submission(String version, String mbti, List<String> answers) {}

	/**
	 * 저장할 결과 JSON을 만든다. 점수와 완료 시각은 클라이언트 값을 받지 않고 서버가 정한다.
	 *
	 * @param code 동점일 때의 선택까지 반영한 여행 유형. 최고 점수인 유형이어야 한다
	 * @param input 제출한 답
	 * @return 답, 유형, 차순위 유형(동점이면 모두), 점수를 담은 JSON
	 * @throws UserException 문항 버전, MBTI, 답 또는 유형이 배점표와 맞지 않으면 INVALID_REQUEST
	 */
	public static String encode(String code, Submission input) {
		JsonNode questions = SPEC.get("questions");
		check(SPEC.get("version").asText().equals(input.version()));
		check(input.mbti() != null && input.mbti().matches("[EI][NS][TF][JP]"));
		check(input.answers() != null && input.answers().size() == questions.size());
		Map<String, Integer> scores = new LinkedHashMap<>();
		for (int i = 0; i < questions.size(); i++) {
			option(questions.get(i), input.answers().get(i)).get("scores").fields().forEachRemaining(entry ->
				scores.merge(entry.getKey(), entry.getValue().asInt(), Integer::sum));
		}
		check(scores.containsKey(code) && scores.get(code).equals(Collections.max(scores.values())));
		int second = scores.keySet().stream().filter(key -> !key.equals(code)).mapToInt(scores::get).max().orElseThrow();
		ObjectNode result = JSON.valueToTree(input);
		result.put("primary", code);
		result.set("secondary", JSON.valueToTree(scores.keySet().stream()
			.filter(key -> !key.equals(code) && scores.get(key) == second).toList()));
		result.set("scores", JSON.valueToTree(scores));
		result.put("completedAt", Instant.now().toString());
		return result.toString();
	}

	/**
	 * 저장된 결과 JSON을 읽는다.
	 *
	 * @param saved 저장된 JSON. 여행 유형만 저장된 계정은 null이다
	 * @return 검사 결과. 저장된 값이 없으면 null
	 */
	public static JsonNode decode(String saved) {
		if (saved == null) {
			return null;
		}
		try {
			return JSON.readTree(saved);
		}
		catch (JsonProcessingException e) {
			throw new IllegalStateException(e);
		}
	}

	private static JsonNode option(JsonNode question, String id) {
		for (JsonNode option : question.get("options")) {
			if (option.get("id").asText().equals(id)) {
				return option;
			}
		}
		throw invalid();
	}

	private static void check(boolean valid) {
		if (!valid) {
			throw invalid();
		}
	}

	private static UserException invalid() {
		return new UserException(ErrorCode.INVALID_REQUEST, "Invalid travel quiz");
	}

	private static JsonNode load() {
		try (var stream = TravelQuiz.class.getResourceAsStream("/travel-quiz-v5.json")) {
			return JSON.readTree(Objects.requireNonNull(stream));
		}
		catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
