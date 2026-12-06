package net.tfminecraft.rulequiz.listener;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;

import net.tfminecraft.rulequiz.RuleQuiz;

public class QuizListener implements Listener {

    private final RuleQuiz plugin;

    public QuizListener(RuleQuiz plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (plugin.getQuizManager().getSession(player) == null) return;

        event.setCancelled(true);
        String message = event.getMessage();
        Bukkit.getScheduler().runTask(plugin, () -> {
            // Look the player up again: they may have left before this runs.
            Player online = Bukkit.getPlayer(player.getUniqueId());
            if (online != null) plugin.getQuizManager().handleAnswer(online, message);
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getQuizManager().remindOnJoin(event.getPlayer());
    }
}
