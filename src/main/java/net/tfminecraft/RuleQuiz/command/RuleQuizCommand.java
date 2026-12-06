package net.tfminecraft.RuleQuiz.command;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.tfminecraft.RuleQuiz.Permissions;
import net.tfminecraft.RuleQuiz.RuleQuiz;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import net.luckperms.api.LuckPermsProvider;

public class RuleQuizCommand implements CommandExecutor {

    private final RuleQuiz plugin;

    public RuleQuizCommand(RuleQuiz plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("rulequiz")) return false;

        // Subcommand: reset
        if (args.length == 1 && args[0].equalsIgnoreCase("reset")) {
            if (!Permissions.isAdmin(sender)) {
                sender.sendMessage("§cYou do not have permission to use this command.");
                return true;
            }

            LuckPerms api = LuckPermsProvider.get();

            // Loop through LuckPerms loaded users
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


            return true;
        }

        // Default command: /rulequiz
        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can run this.");
            return true;
        }

        Player player = (Player) sender;

        if (plugin.getQuizManager().getSession(player) != null) {
            player.sendMessage("§cYou're already doing the quiz.");
            return true;
        }

        plugin.getQuizManager().startQuiz(player);
        return true;
    }
}

