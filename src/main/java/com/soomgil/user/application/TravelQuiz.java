package com.soomgil.user.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.soomgil.global.error.ErrorCode;
import com.soomgil.user.domain.model.UserException;
import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 본인의 v5 답변을 검증하고 서버의 확정 배점표로 결과를 재구성한다. */
public final class TravelQuiz {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final JsonNode SPEC = load();
    private TravelQuiz() {}

    /** answers는 고정 문항 순서의 보기 ID이며 code는 동점 선택까지 반영한 주 성향이다. */
    public record Submission(String version, String mbti, List<String> answers) {}

    private static JsonNode load() {
        try (var stream = TravelQuiz.class.getResourceAsStream("/travel-quiz-v5.json")) {
            return JSON.readTree(Objects.requireNonNull(stream));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void check(boolean valid) {
        if (!valid) throw new UserException(ErrorCode.INVALID_REQUEST, "Invalid travel quiz");
    }

    /** 공동 순위는 모두 보존하며 클라이언트가 보낸 점수나 완료 시각은 신뢰하지 않는다. */
    public static String encode(String code, Submission input) {
        var questions = SPEC.get("questions");
        check(SPEC.get("version").asText().equals(input.version()));
        check(input.mbti() != null && input.mbti().matches("[EI][NS][TF][JP]"));
        check(input.answers() != null && input.answers().size() == questions.size());
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (int i = 0; i < questions.size(); i++) {
            boolean found = false;
            for (var option : questions.get(i).get("options")) {
                if (!option.get("id").asText().equals(input.answers().get(i))) continue;
                option.get("scores").fields().forEachRemaining(entry ->
                    scores.merge(entry.getKey(), entry.getValue().asInt(), Integer::sum));
                found = true;
                break;
            }
            check(found);
        }
        check(scores.containsKey(code) && scores.get(code).equals(java.util.Collections.max(scores.values())));
        var second = scores.keySet().stream().filter(k -> !k.equals(code)).mapToInt(scores::get).max().orElseThrow();
        ObjectNode result = JSON.valueToTree(input);
        result.put("primary", code);
        result.set("secondary", JSON.valueToTree(scores.keySet().stream()
            .filter(k -> !k.equals(code) && scores.get(k) == second).toList()));
        result.set("scores", JSON.valueToTree(scores));
        result.put("completedAt", Instant.now().toString());
        return result.toString();
    }

    /** 기존 4종만 저장된 계정의 상세 결과는 비어 있다. */
    public static JsonNode decode(String saved) {
        if (saved == null) return null;
        try {
            return JSON.readTree(saved);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
