package net.tfminecraft.rulequiz.quiz;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class QuestionTest {

    private final Question question = new Question("Example?", List.of("blue", "code 9.9", "(9.9)", "Green."));

    @Test
    void writingStyleDoesNotMakeAnAnswerWrong() {
        assertTrue(question.isCorrect("Blue."));
        assertTrue(question.isCorrect(" BLUE !"));
        assertTrue(question.isCorrect("Code   9.9"));
        assertTrue(question.isCorrect("(9.9)"));
        assertTrue(question.isCorrect("green"));
    }

    @Test
    void otherAnswersStayWrong() {
        assertFalse(question.isCorrect("not blue"));
        assertFalse(question.isCorrect("99"));
        assertFalse(question.isCorrect("9.9 code"));
        assertFalse(question.isCorrect("..."));
        assertFalse(new Question("Example?", List.of("")).isCorrect("."));
    }
}
