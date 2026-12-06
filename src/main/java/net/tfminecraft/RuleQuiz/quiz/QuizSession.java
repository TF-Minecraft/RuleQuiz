package net.tfminecraft.RuleQuiz.quiz;

import java.util.List;

import org.bukkit.entity.Player;

import net.tfminecraft.RuleQuiz.RuleQuiz;

public class QuizSession {
    private final Player player;
    private final List<Question> questions;
    private int current = 0;
    private int mistakes;

    public QuizSession(Player player, List<Question> questions, int mistakes) {
        this.player = player;
        this.questions = questions;
        this.mistakes = mistakes;
    }

    public void handleAnswer(String message) {
        if (current >= questions.size()) return;

        Question q = questions.get(current);
        if (q.isCorrect(message)) {
            player.sendMessage("§aCorrect!");
            current++;
            if (current >= questions.size()) {
                complete();
            } else {
                nextQuestion();
            }
        } else {
            mistakes--;
            player.sendMessage("§cIncorrect! Remaining mistakes: " + mistakes);
            RuleQuiz.getInstance().getQuizManager().getMistakeTracker().setMistakes(player.getUniqueId(), mistakes);
            
            if (mistakes <= 0) {
                player.sendMessage("§cYou failed the quiz.");
                RuleQuiz.getInstance().getQuizManager().endSession(player, false);
            }
        }
    }


    public void nextQuestion() {
        if (current >= questions.size()) return;

        Question q = questions.get(current);
        player.sendTitle("§eQuestion " + (current + 1), "§7View in chat", 10, 60, 10);
        player.sendMessage("§7------------------------------------");
        player.sendMessage(q.getQuestion());
        player.sendMessage("§7------------------------------------");
    }

    public void complete() {
        player.sendMessage("§aYou have completed the rule quiz!");
        // You will implement what happens here.
        RuleQuiz.getInstance().getQuizManager().endSession(player, true);
    }
}
