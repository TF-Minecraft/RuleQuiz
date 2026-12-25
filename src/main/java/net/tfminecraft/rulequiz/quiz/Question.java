package net.tfminecraft.rulequiz.quiz;

import java.util.List;
import java.util.Locale;

public class Question {
    private final String question;
    private final List<String> answers;

    public Question(String question, List<String> answers) {
        this.question = question;
        this.answers = answers;
    }

    public String getQuestion() {
        return question;
    }

    public boolean isCorrect(String input) {
        String given = normalise(input);
        if (given.isEmpty()) return false;
        for (String answer : answers) {
            if (given.equals(normalise(answer))) return true;
        }
        return false;
    }

    /** Capitals, extra spaces and closing punctuation never decide whether an answer is right. */
    private static String normalise(String answer) {
        return answer.toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("\\s+", " ")
                .replaceAll("[ .,!]+$", "");
    }
}
