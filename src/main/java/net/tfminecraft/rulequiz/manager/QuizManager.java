package net.tfminecraft.rulequiz.manager;

import java.io.File;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.tfminecraft.rulequiz.RuleQuiz;
import net.tfminecraft.rulequiz.quiz.MistakeTracker;
import net.tfminecraft.rulequiz.quiz.Question;
import net.tfminecraft.rulequiz.quiz.QuizSession;
import net.tfminecraft.rulequiz.text.QuizText;

public class QuizManager {

    /** Delay before repeating an unfinished question on join, so it lands after join messages. */
    private static final long JOIN_REMINDER_TICKS = 60L;
    private static final Component LINE = QuizText.info("<sep>------------------------------------");
    private static final Title.Times TITLE_TIMES =
            Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(500));

    private final RuleQuiz plugin;
    private final List<Question> questions = new ArrayList<>();
    // Read from the async chat thread, so it must be thread-safe.
    private final Map<UUID, QuizSession> sessions = new ConcurrentHashMap<>();
    private final MistakeTracker mistakeTracker;

    public QuizManager(RuleQuiz plugin) {
        this.plugin = plugin;
        this.mistakeTracker = new MistakeTracker(
                new File(plugin.getDataFolder(), "mistakes.json"),
                plugin.getConfig().getInt("max-mistakes", 3),
                plugin.getConfig().getInt("refill-hours", 6),
                System::currentTimeMillis,
                plugin.getLogger());
        loadQuestions();
    }

    public MistakeTracker getMistakeTracker() {
        return mistakeTracker;
    }

    private void loadQuestions() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("questions");
        if (section == null) return;

        for (String key : section.getKeys(false)) {
            ConfigurationSection entry = section.getConfigurationSection(key);
            if (entry == null) continue;
            questions.add(new Question(entry.getString("question", ""), entry.getStringList("answers")));
        }
    }

    public void startQuiz(Player player) {
        UUID uuid = player.getUniqueId();
        QuizSession existing = sessions.get(uuid);
        if (existing != null) {
            player.sendMessage(QuizText.info("You're already doing the quiz. Here is your current question:"));
            showQuestion(player, existing);
            return;
        }

        if (player.hasPermission("rulequiz.completed")) {
            player.sendMessage(QuizText.info("You have already completed the rule quiz."));
            return;
        }
        if (mistakeTracker.getMistakes(uuid) <= 0) {
            String timeLeft = mistakeTracker.getTimeUntilNextRefill(uuid);
            player.sendMessage(QuizText.error("You have no attempts left. Next attempt in <val><time></val>.",
                    QuizText.arg("time", timeLeft)));
            return;
        }

        int amount = plugin.getConfig().getInt("amount", 3);
        QuizSession session = new QuizSession(uuid, getRandomQuestions(amount));
        if (session.isFinished()) {
            player.sendMessage(QuizText.error("The rule quiz has no questions set up. Please tell a staff member."));
            return;
        }
        sessions.put(uuid, session);
        showQuestion(player, session);
    }

    /** Shows the player's current question again. Returns false when they are not doing the quiz. */
    public boolean repeatQuestion(Player player) {
        QuizSession session = sessions.get(player.getUniqueId());
        if (session == null) return false;
        showQuestion(player, session);
        return true;
    }

    private void showQuestion(Player player, QuizSession session) {
        Question q = session.getCurrentQuestion();
        if (q == null) return;
        var number = QuizText.arg("number", session.getQuestionNumber() + "/" + session.getQuestionCount());
        player.showTitle(Title.title(
                QuizText.prompt("Question <val><number></val>", number),
                QuizText.info("View in chat"),
                TITLE_TIMES));
        player.sendMessage(LINE);
        player.sendMessage(QuizText.question(q.getQuestion()));
        player.sendMessage(QuizText.info("Question <val><number></val> <sep>·</sep> Mistakes left: <val><left></val>",
                number, QuizText.arg("left", mistakeTracker.getMistakes(player.getUniqueId()))));
        player.sendMessage(QuizText.info(
                "Type your answer in chat, without a command. <accent>/rulequiz question</accent> shows the question again."));
        player.sendMessage(LINE);
    }

    /** Called on the main thread with a chat message from a player doing the quiz. */
    public void handleAnswer(Player player, String message) {
        UUID uuid = player.getUniqueId();
        QuizSession session = sessions.get(uuid);
        if (session == null) return;

        if (session.answer(message)) {
            player.sendMessage(QuizText.success("Correct!"));
            if (session.isFinished()) {
                player.sendMessage(QuizText.success("You have completed the rule quiz!"));
                endSession(player, true);
            } else {
                showQuestion(player, session);
            }
            return;
        }

        mistakeTracker.loseMistake(uuid);
        int left = mistakeTracker.getMistakes(uuid);
        player.sendMessage(QuizText.error("Incorrect! Mistakes left: <val><left></val>", QuizText.arg("left", left)));
        if (left <= 0) {
            failSession(player);
        }
    }

    private void failSession(Player player) {
        player.sendMessage(QuizText.error("You failed the quiz. Next attempt in <val><time></val>.",
                QuizText.arg("time", mistakeTracker.getTimeUntilNextRefill(player.getUniqueId()))));
        endSession(player, false);
    }

    /** Repeats an unfinished question shortly after the player joins, so it cannot be missed. */
    public void remindOnJoin(Player player) {
        UUID uuid = player.getUniqueId();
        if (!sessions.containsKey(uuid)) return;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player online = Bukkit.getPlayer(uuid);
            QuizSession session = sessions.get(uuid);
            if (online == null || session == null) return;
            online.sendMessage(QuizText.prompt(
                    "You have an unfinished rule quiz. Answer the question below in chat to continue."));
            showQuestion(online, session);
        }, JOIN_REMINDER_TICKS);
    }

    private List<Question> getRandomQuestions(int amount) {
        List<Question> copy = new ArrayList<>(questions);
        Collections.shuffle(copy);
        return copy.subList(0, Math.min(amount, copy.size()));
    }

    public QuizSession getSession(Player player) {
        return sessions.get(player.getUniqueId());
    }

    public boolean hasSession(UUID uuid) {
        return sessions.containsKey(uuid);
    }

    /** Ends any running attempt and clears all strikes. Returns true if an attempt was running. */
    public boolean resetPlayer(UUID uuid) {
        boolean hadSession = sessions.remove(uuid) != null;
        mistakeTracker.reset(uuid);
        return hadSession;
    }

    /**
     * Sets a player's strikes. If that leaves no mistakes while they are doing the
     * quiz, the attempt fails. Returns the new strike count.
     */
    public int setStrikes(UUID uuid, int strikes) {
        mistakeTracker.setStrikes(uuid, strikes);
        if (mistakeTracker.getMistakes(uuid) <= 0 && sessions.containsKey(uuid)) {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null) {
                failSession(online);
            } else {
                sessions.remove(uuid);
            }
        }
        return mistakeTracker.getStrikes(uuid);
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
            List<Map<?, ?>> promotions = plugin.getConfig().getMapList("promotions");

            for (Map<?, ?> map : promotions) {
                String from = (String) map.get("from");
                String to = (String) map.get("to");

                if (from != null && to != null) {
                    if (p.hasPermission(from)) {
                        // Remove old permission
                        user.data().remove(Node.builder(from).build());
                        // Add new permission
                        user.data().add(Node.builder(to).build());
                        String rank = QuizText.rankName(to);
                        if (!rank.isEmpty()) {
                            p.sendMessage(QuizText.success("You have been promoted to <val><rank></val>.",
                                    QuizText.arg("rank", rank)));
                        }
                    }
                }
            }

            // Save LuckPerms changes
            api.getUserManager().saveUser(user).whenComplete((done, error) -> {
                if (error != null) reportUnsaved(p.getUniqueId(), error);
            });
        }
    }

    /** Without this the pass would be gone once the player leaves the Lobby, and nobody would know why. */
    private void reportUnsaved(UUID uuid, Throwable error) {
        plugin.getLogger().log(Level.SEVERE, "LuckPerms could not save the passed rule quiz of " + uuid, error);
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player online = Bukkit.getPlayer(uuid);
            if (online != null) {
                online.sendMessage(QuizText.error("Your quiz result could not be saved. Please tell a staff member."));
            }
        });
    }
}
