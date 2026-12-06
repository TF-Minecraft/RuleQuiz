package net.tfminecraft.rulequiz.quiz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class QuizSessionTest {

    private final Question first = new Question("Is ERP allowed?", List.of("no"));
    private final Question second = new Question("KOS rule code?", List.of("2.5", "rule 2.5"));

    @Test
    void wrongAnswerStaysOnTheSameQuestion() {
        QuizSession session = new QuizSession(UUID.randomUUID(), List.of(first, second));
        assertFalse(session.answer("yes"));
        assertSame(first, session.getCurrentQuestion());
        assertEquals(1, session.getQuestionNumber());
    }

    @Test
    void correctAnswersAdvanceToTheEnd() {
        QuizSession session = new QuizSession(UUID.randomUUID(), List.of(first, second));
        assertTrue(session.answer("  NO "));
        assertSame(second, session.getCurrentQuestion());
        assertEquals("2/2", session.getQuestionNumber() + "/" + session.getQuestionCount());
        assertTrue(session.answer("Rule 2.5"));
        assertTrue(session.isFinished());
        assertNull(session.getCurrentQuestion());
        assertFalse(session.answer("no"));
    }

    @Test
    void emptySessionIsFinished() {
        assertTrue(new QuizSession(UUID.randomUUID(), List.of()).isFinished());
    }
}
