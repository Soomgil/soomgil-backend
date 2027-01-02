package com.soomgil.user.application;

import com.soomgil.user.domain.model.UserException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TravelQuizTest {
    private TravelQuiz.Submission input(String answers) {
        return new TravelQuiz.Submission("5.0.0", "ISTJ", java.util.List.of(answers.split("")));
    }

    @Test
    void computesScoresAndPreservesTieChoice() {
        var input = input("bddbbdbdbbdd");
        var saved = TravelQuiz.decode(TravelQuiz.encode("REST", input));
        assertEquals("REST", saved.get("primary").asText());
        assertEquals("BITE", saved.get("secondary").get(0).asText());
        assertEquals(19, saved.at("/scores/REST").asInt());
        assertEquals(19, saved.at("/scores/BITE").asInt());
        assertEquals(2, saved.at("/scores/TREK").asInt());
        assertEquals(1, saved.at("/scores/SNAP").asInt());
        assertThrows(UserException.class, () -> TravelQuiz.encode("SNAP", input));
        assertThrows(UserException.class, () -> TravelQuiz.encode("REST", input("ddd")));
        assertThrows(UserException.class, () -> TravelQuiz.encode("REST", input("dddddddddddx")));
    }
}
