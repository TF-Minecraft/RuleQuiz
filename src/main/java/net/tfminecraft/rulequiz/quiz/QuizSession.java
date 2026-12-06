package net.tfminecraft.rulequiz.quiz;

import java.util.List;
import java.util.UUID;

/**
 * One player's quiz attempt. Holds the player's UUID rather than the Player
 * object, so the attempt survives a disconnect and resumes on rejoin.
 */
public class QuizSession {

    private final UUID playerId;
    private final List<Question> questions;
    private int current = 0;

    public QuizSession(UUID playerId, List<Question> questions) {
        this.playerId = playerId;
        this.questions = List.copyOf(questions);
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public Question getCurrentQuestion() {
        return isFinished() ? null : questions.get(current);
    }

    /** 1-based number of the current question. */
    public int getQuestionNumber() {
        return current + 1;
    }

    public int getQuestionCount() {
        return questions.size();
    }

    public boolean isFinished() {
        return current >= questions.size();
    }

    /** Checks an answer to the current question and moves on when it is correct. */
    public boolean answer(String input) {
        Question q = getCurrentQuestion();
        if (q == null || !q.isCorrect(input)) return false;
        current++;
        return true;
    }
}
