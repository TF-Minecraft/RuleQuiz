package net.tfminecraft.RuleQuiz.manager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.tfminecraft.RuleQuiz.RuleQuiz;
import net.tfminecraft.RuleQuiz.quiz.MistakeTracker;
import net.tfminecraft.RuleQuiz.quiz.Question;
import net.tfminecraft.RuleQuiz.quiz.QuizSession;

public class QuizManager {
    private final RuleQuiz plugin;
    private final List<Question> questions = new ArrayList<>();
    private final Map<UUID, QuizSession> sessions = new HashMap<>();
    private final MistakeTracker mistakeTracker = new MistakeTracker();

    public MistakeTracker getMistakeTracker() {
        return mistakeTracker;
    }


    public QuizManager(RuleQuiz plugin) {
        this.plugin = plugin;
        loadQuestions();
    }

    private void loadQuestions() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("questions");
        if (section == null) return;

        for (String key : section.getKeys(false)) {
            String questionText = section.getConfigurationSection(key).getString("question");
            List<String> answers = section.getConfigurationSection(key).getStringList("answers");
            questions.add(new Question(questionText, answers));
        }
    }

    public void startQuiz(Player player) {
        int amount = plugin.getConfig().getInt("amount", 3);
        UUID uuid = player.getUniqueId();
        int playerMistakes = mistakeTracker.getMistakes(uuid);
        if(player.hasPermission("rulequiz.completed")) {
            player.sendMessage("§aYou have already completed the Rule Quiz");
            return;
        }
        if (playerMistakes == 0) {
            String timeLeft = mistakeTracker.getTimeUntilNextRefill(uuid);
            player.sendMessage("§cYou have no attempts left. Next attempt in §e" + timeLeft + "h§c.");
            return;
        }

        QuizSession session = new QuizSession(player, getRandomQuestions(amount), playerMistakes);
        sessions.put(uuid, session);
        session.nextQuestion();
    }



    private List<Question> getRandomQuestions(int amount) {
        List<Question> copy = new ArrayList<>(questions);
        Collections.shuffle(copy);
        return copy.subList(0, Math.min(amount, copy.size()));
    }

    public QuizSession getSession(Player player) {
        return sessions.get(player.getUniqueId());
    }

    public void endSession(Player p, boolean completed) {
        sessions.remove(p.getUniqueId());

        if (!completed) return;

        if (p.hasPermission("rulequiz.completed")) return;

        RegisteredServiceProvider<LuckPerms> provider = Bukkit.getServicesManager().getRegistration(LuckPerms.class);
        if (provider != null) {
            LuckPerms api = provider.getProvider();
            User user = api.getPlayerAdapter(Player.class).getUser(p);

            // Always add main completion permission
            user.data().add(Node.builder("rulequiz.completed").build());

            // Handle promotions
            List<Map<?, ?>> promotions = RuleQuiz.getInstance().getConfig().getMapList("promotions");

            for (Map<?, ?> map : promotions) {
                String from = (String) map.get("from");
                String to = (String) map.get("to");

                if (from != null && to != null) {
                    if (p.hasPermission(from)) {
                        // Remove old permission
                        user.data().remove(Node.builder(from).build());
                        // Add new permission
                        user.data().add(Node.builder(to).build());
                        p.sendMessage("§aYou have been promoted: §f" + from + " §7-> §f" + to);
                    }
                }
            }

            // Save LuckPerms changes
            api.getUserManager().saveUser(user);
        }
    }
}
