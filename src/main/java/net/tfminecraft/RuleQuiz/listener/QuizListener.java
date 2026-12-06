package net.tfminecraft.RuleQuiz.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;

import net.tfminecraft.RuleQuiz.RuleQuiz;
import net.tfminecraft.RuleQuiz.quiz.QuizSession;

public class QuizListener implements Listener {

    private final RuleQuiz plugin;

    public QuizListener(RuleQuiz plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        QuizSession session = plugin.getQuizManager().getSession(player);

        if (session != null) {
            event.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin, () -> session.handleAnswer(event.getMessage()));
        }
    }
}
