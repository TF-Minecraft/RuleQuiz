package net.tfminecraft.rulequiz.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.node.Node;
import net.tfminecraft.rulequiz.Permissions;
import net.tfminecraft.rulequiz.RuleQuiz;
import net.tfminecraft.rulequiz.manager.QuizManager;
import net.tfminecraft.rulequiz.quiz.MistakeTracker;
import net.tfminecraft.rulequiz.text.QuizText;

public class RuleQuizCommand implements TabExecutor {

    private static final List<String> PLAYER_SUBCOMMANDS = List.of("question", "help");
    private static final List<String> ADMIN_SUBCOMMANDS = List.of("reset", "strikes", "resetall");
    private static final List<String> STRIKE_ACTIONS = List.of("give", "take", "set");

    private final RuleQuiz plugin;

    public RuleQuizCommand(RuleQuiz plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("rulequiz")) return false;

        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        boolean admin = Permissions.isAdmin(sender);

        switch (sub) {
            case "question", "q", "repeat" -> {
                return question(sender, args.length > 1);
            }
            case "help" -> {
                help(sender, admin);
                return true;
            }
            case "reset", "strikes", "resetall" -> {
                if (!admin) {
                    sender.sendMessage(QuizText.error("You don't have permission to do that."));
                    return true;
                }
                switch (sub) {
                    case "reset" -> reset(sender, args);
                    case "strikes" -> strikes(sender, args);
                    default -> resetAll(sender, args);
                }
                return true;
            }
            default -> {
                if (!sub.isEmpty() && admin) {
                    help(sender, true);
                    return true;
                }
                if (!sub.isEmpty() && sender instanceof Player player
                        && plugin.getQuizManager().hasSession(player.getUniqueId())) {
                    return question(sender, true);
                }
                return start(sender);
            }
        }
    }

    private boolean start(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(QuizText.error("Only players can use this command."));
            return true;
        }
        plugin.getQuizManager().startQuiz(player);
        return true;
    }

    /** @param extraWords the player typed something behind the command, most likely their answer */
    private boolean question(CommandSender sender, boolean extraWords) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(QuizText.error("Only players can use this command."));
            return true;
        }
        QuizManager manager = plugin.getQuizManager();
        if (!manager.hasSession(player.getUniqueId())) {
            player.sendMessage(QuizText.error("You're not doing the quiz. Use <accent>/rulequiz</accent> to start it."));
            return true;
        }
        if (extraWords) {
            player.sendMessage(QuizText.error("That was not counted as an answer. Type your answer in chat, without a command."));
        }
        manager.repeatQuestion(player);
        return true;
    }

    private void help(CommandSender sender, boolean admin) {
        sender.sendMessage(QuizText.info("<accent><bold>Rule quiz commands"));
        helpLine(sender, "/rulequiz", "start the quiz, or show your current question");
        helpLine(sender, "/rulequiz question", "show your current question again");
        if (!admin) return;
        helpLine(sender, "/rulequiz reset <player>", "end their attempt and clear their strikes");
        helpLine(sender, "/rulequiz strikes <player>", "show their strikes");
        helpLine(sender, "/rulequiz strikes <player> <give|take|set> <amount>", "change their strikes");
        helpLine(sender, "/rulequiz resetall confirm", "remove quiz completion from every player");
    }

    private static void helpLine(CommandSender sender, String command, String explanation) {
        sender.sendMessage(QuizText.info("<sep>■</sep> <accent><command></accent> - <explanation>",
                QuizText.arg("command", command), QuizText.arg("explanation", explanation)));
    }

    private static void usage(CommandSender sender, String command) {
        sender.sendMessage(QuizText.info("Usage: <accent><command></accent>", QuizText.arg("command", command)));
    }

    private void reset(CommandSender sender, String[] args) {
        if (args.length != 2) {
            usage(sender, "/rulequiz reset <player>");
            return;
        }
        OfflinePlayer target = findPlayer(sender, args[1]);
        if (target == null) return;

        UUID uuid = target.getUniqueId();
        boolean hadSession = plugin.getQuizManager().resetPlayer(uuid);
        sender.sendMessage(QuizText.staff("Reset the rule quiz for <val><name></val>: "
                + (hadSession ? "ended their unfinished attempt and " : "")
                + "cleared their strikes.", QuizText.arg("name", name(target))));

        Player online = target.getPlayer();
        if (online != null && online != sender) {
            online.sendMessage(QuizText.info(
                    "Your rule quiz was reset by staff. Use <accent>/rulequiz</accent> to start it again."));
        }
    }

    private void strikes(CommandSender sender, String[] args) {
        if (args.length != 2 && args.length != 4) {
            usage(sender, "/rulequiz strikes <player> [give|take|set <amount>]");
            return;
        }
        OfflinePlayer target = findPlayer(sender, args[1]);
        if (target == null) return;

        UUID uuid = target.getUniqueId();
        QuizManager manager = plugin.getQuizManager();
        MistakeTracker tracker = manager.getMistakeTracker();

        if (args.length == 4) {
            String action = args[2].toLowerCase(Locale.ROOT);
            int amount;
            try {
                amount = Integer.parseInt(args[3]);
            } catch (NumberFormatException e) {
                sender.sendMessage(QuizText.error("Amount must be a whole number."));
                return;
            }
            if (amount < 0) {
                sender.sendMessage(QuizText.error("Amount cannot be negative."));
                return;
            }
            int current = tracker.getStrikes(uuid);
            int updated;
            switch (action) {
                case "give" -> updated = current + amount;
                case "take" -> updated = current - amount;
                case "set" -> updated = amount;
                default -> {
                    sender.sendMessage(QuizText.error("Use give, take or set."));
                    return;
                }
            }
            manager.setStrikes(uuid, updated);

            Player online = target.getPlayer();
            if (online != null && online != sender) {
                online.sendMessage(QuizText.info("Staff changed your rule quiz strikes to <val><strikes></val>.",
                        QuizText.arg("strikes", tracker.getStrikes(uuid) + "/" + tracker.getMaxMistakes())));
            }
        }

        int strikes = tracker.getStrikes(uuid);
        int max = tracker.getMaxMistakes();
        String status = "<val><name></val> has <val><strikes></val> strikes ("
                + (max - strikes) + (max - strikes == 1 ? " mistake left)" : " mistakes left)");
        if (strikes > 0) {
            status += ", next one clears in <val><time></val>";
        }
        if (manager.hasSession(uuid)) {
            status += ", quiz in progress";
        }
        sender.sendMessage(QuizText.staff(status + ".",
                QuizText.arg("name", name(target)),
                QuizText.arg("strikes", strikes + "/" + max),
                QuizText.arg("time", tracker.getTimeUntilNextRefill(uuid))));
    }

    private void resetAll(CommandSender sender, String[] args) {
        if (args.length != 2 || !args[1].equalsIgnoreCase("confirm")) {
            sender.sendMessage(QuizText.prompt(
                    "This removes rulequiz.completed from every player, so they all have to retake the quiz."));
            sender.sendMessage(QuizText.prompt("Run <accent>/rulequiz resetall confirm</accent> to do it."));
            return;
        }

        LuckPerms api = LuckPermsProvider.get();

        api.getUserManager().searchAll(
            api.getNodeMatcherFactory().key("rulequiz.completed")
        ).thenCompose(results -> {
            // One true or false per player: whether the change was saved.
            List<CompletableFuture<Boolean>> changes = new ArrayList<>();
            results.keySet().forEach(uuid -> changes.add(removeCompletion(api, uuid)));
            return CompletableFuture.allOf(changes.toArray(CompletableFuture[]::new))
                    .thenApply(done -> changes.stream().map(CompletableFuture::join).toList());
        }).whenComplete((saved, error) -> {
            // Logged here already: the server may stop, or the staff member leave, before the reply is sent.
            if (error != null) {
                plugin.getLogger().log(Level.SEVERE, "Could not look up who completed the rule quiz", error);
            } else {
                plugin.getLogger().info("Rule quiz completion removed from "
                        + saved.stream().filter(ok -> ok).count() + " of " + saved.size() + " players");
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (error != null) {
                    sender.sendMessage(QuizText.error("Could not look up who completed the quiz. See the server log."));
                } else {
                    reportResetAll(sender, saved);
                }
            });
        });
    }

    private CompletableFuture<Boolean> removeCompletion(LuckPerms api, UUID uuid) {
        return api.getUserManager().loadUser(uuid).thenCompose(user -> {
            user.data().remove(Node.builder("rulequiz.completed").build());
            return api.getUserManager().saveUser(user);
        }).handle((done, error) -> {
            if (error != null) {
                plugin.getLogger().log(Level.SEVERE, "Could not remove rulequiz.completed from " + uuid, error);
            }
            return error == null;
        });
    }

    private static void reportResetAll(CommandSender sender, List<Boolean> saved) {
        if (saved.isEmpty()) {
            sender.sendMessage(QuizText.staff("No players have completed the quiz."));
            return;
        }
        long removed = saved.stream().filter(ok -> ok).count();
        sender.sendMessage(QuizText.staff("Players who have to retake the quiz: <val><removed></val>.",
                QuizText.arg("removed", removed)));
        if (removed < saved.size()) {
            sender.sendMessage(QuizText.error("Players that could not be changed: <val><failed></val>. See the server log.",
                    QuizText.arg("failed", saved.size() - removed)));
        }
    }

    /** Finds an online or previously seen player by name or UUID, without a Mojang lookup. */
    private OfflinePlayer findPlayer(CommandSender sender, String input) {
        Player online = Bukkit.getPlayerExact(input);
        if (online != null) return online;

        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(input);
        if (cached != null) return cached;

        try {
            OfflinePlayer byId = Bukkit.getOfflinePlayer(UUID.fromString(input));
            if (byId.hasPlayedBefore()) return byId;
        } catch (IllegalArgumentException ignored) {
            // Not a UUID.
        }
        sender.sendMessage(QuizText.error("No player named <val><name></val> has joined this server.",
                QuizText.arg("name", input)));
        return null;
    }

    private static String name(OfflinePlayer player) {
        String name = player.getName();
        return name != null ? name : player.getUniqueId().toString();
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        boolean admin = Permissions.isAdmin(sender);
        List<String> options = new ArrayList<>();

        if (args.length == 1) {
            options.addAll(PLAYER_SUBCOMMANDS);
            if (admin) options.addAll(ADMIN_SUBCOMMANDS);
        } else if (admin && args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("reset") || sub.equals("strikes")) {
                Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
            } else if (sub.equals("resetall")) {
                options.add("confirm");
            }
        } else if (admin && args.length == 3 && args[0].equalsIgnoreCase("strikes")) {
            options.addAll(STRIKE_ACTIONS);
        }

        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(prefix));
        return options;
    }
}
