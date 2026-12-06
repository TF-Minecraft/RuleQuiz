package net.tfminecraft.RuleQuiz.quiz;

import java.util.List;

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
        String msg = input.trim().toLowerCase();
        for (String answer : answers) {
            if (msg.equalsIgnoreCase(answer.trim())) return true;
        }
        return false;
    }
}
