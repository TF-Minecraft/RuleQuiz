package net.tfminecraft.rulequiz.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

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
                return question(sender);
            }
            case "help" -> {
                help(sender, admin);
                return true;
            }
            case "reset", "strikes", "resetall" -> {
                if (!admin) {
                    sender.sendMessage("§cYou do not have permission to use this command.");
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
                return start(sender);
            }
        }
    }

    private boolean start(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can run this.");
            return true;
        }
        plugin.getQuizManager().startQuiz(player);
        return true;
    }

    private boolean question(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can run this.");
            return true;
        }
        if (!plugin.getQuizManager().repeatQuestion(player)) {
            player.sendMessage("§cYou're not doing the quiz. Use §f/rulequiz §cto start it.");
        }
        return true;
    }

    private void help(CommandSender sender, boolean admin) {
        sender.sendMessage("§eRule quiz commands:");
        sender.sendMessage("§f/rulequiz §7- start the quiz, or show your current question");
        sender.sendMessage("§f/rulequiz question §7- show your current question again");
        if (!admin) return;
        sender.sendMessage("§f/rulequiz reset <player> §7- end their attempt and clear their strikes");
        sender.sendMessage("§f/rulequiz strikes <player> §7- show their strikes");
        sender.sendMessage("§f/rulequiz strikes <player> <give|take|set> <amount> §7- change their strikes");
        sender.sendMessage("§f/rulequiz resetall confirm §7- remove quiz completion from every player");
    }

    private void reset(CommandSender sender, String[] args) {
        if (args.length != 2) {
            sender.sendMessage("§cUsage: /rulequiz reset <player>");
            return;
        }
        OfflinePlayer target = findPlayer(sender, args[1]);
        if (target == null) return;

        UUID uuid = target.getUniqueId();
        boolean hadSession = plugin.getQuizManager().resetPlayer(uuid);
        sender.sendMessage("§aReset the rule quiz for §f" + name(target) + "§a: "
                + (hadSession ? "ended their unfinished attempt and " : "")
                + "cleared their strikes.");

        Player online = target.getPlayer();
        if (online != null && online != sender) {
            online.sendMessage("§aYour rule quiz was reset by staff. Use §f/rulequiz §ato start it again.");
        }
    }

    private void strikes(CommandSender sender, String[] args) {
        if (args.length != 2 && args.length != 4) {
            sender.sendMessage("§cUsage: /rulequiz strikes <player> [give|take|set <amount>]");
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
                sender.sendMessage("§cAmount must be a whole number.");
                return;
            }
            if (amount < 0) {
                sender.sendMessage("§cAmount cannot be negative.");
                return;
            }
            int current = tracker.getStrikes(uuid);
            int updated;
            switch (action) {
                case "give" -> updated = current + amount;
                case "take" -> updated = current - amount;
                case "set" -> updated = amount;
                default -> {
                    sender.sendMessage("§cUse give, take or set.");
                    return;
                }
            }
            manager.setStrikes(uuid, updated);

            Player online = target.getPlayer();
            if (online != null && online != sender) {
                online.sendMessage("§eStaff changed your rule quiz strikes to §f"
                        + tracker.getStrikes(uuid) + "/" + tracker.getMaxMistakes() + "§e.");
            }
        }

        int strikes = tracker.getStrikes(uuid);
        int max = tracker.getMaxMistakes();
        String status = "§f" + name(target) + " §7has §f" + strikes + "/" + max + " §7strikes ("
                + (max - strikes) + (max - strikes == 1 ? " mistake left)" : " mistakes left)");
        if (strikes > 0) {
            status += ", next one clears in §f" + tracker.getTimeUntilNextRefill(uuid) + "§7";
        }
        if (manager.hasSession(uuid)) {
            status += ", quiz in progress";
        }
        sender.sendMessage(status + ".");
    }

    private void resetAll(CommandSender sender, String[] args) {
        if (args.length != 2 || !args[1].equalsIgnoreCase("confirm")) {
            sender.sendMessage("§cThis removes rulequiz.completed from every player, so they all have to retake the quiz.");
            sender.sendMessage("§cRun §f/rulequiz resetall confirm §cto do it.");
            return;
        }

        LuckPerms api = LuckPermsProvider.get();

        api.getUserManager().searchAll(
            api.getNodeMatcherFactory().key("rulequiz.completed")
        ).thenAccept(results -> {
            if (results.isEmpty()) {
                sender.sendMessage("§eNo players found with rulequiz.completed permission.");
                return;
            }

            results.forEach((uuid, nodes) -> {
                api.getUserManager().loadUser(uuid).thenAccept(user -> {
                    user.data().remove(Node.builder("rulequiz.completed").build());
                    api.getUserManager().saveUser(user);
                    sender.sendMessage("§aRemoved rulequiz.completed from: " + user.getUsername());
                });
            });
        });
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
        sender.sendMessage("§cNo player named §f" + input + " §chas joined this server.");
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
