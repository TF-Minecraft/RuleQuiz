package net.tfminecraft.rulequiz;

import org.bukkit.plugin.java.JavaPlugin;

import net.tfminecraft.rulequiz.command.RuleQuizCommand;
import net.tfminecraft.rulequiz.listener.QuizListener;
import net.tfminecraft.rulequiz.manager.QuizManager;

public class RuleQuiz extends JavaPlugin {
    private static RuleQuiz instance;
    private QuizManager quizManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        this.quizManager = new QuizManager(this);
        
        RuleQuizCommand command = new RuleQuizCommand(this);
        getCommand("rulequiz").setExecutor(command);
        getCommand("rulequiz").setTabCompleter(command);
        getServer().getPluginManager().registerEvents(new QuizListener(this), this);
    }

    public static RuleQuiz getInstance() {
        return instance;
    }

    public QuizManager getQuizManager() {
        return quizManager;
    }
    
}
