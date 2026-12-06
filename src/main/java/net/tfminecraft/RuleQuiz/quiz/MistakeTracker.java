package net.tfminecraft.RuleQuiz.quiz;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.tfminecraft.RuleQuiz.RuleQuiz;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MistakeTracker {

    private static class PlayerData {
        int mistakes;
        long lastRefill;

        PlayerData(int mistakes, long lastRefill) {
            this.mistakes = mistakes;
            this.lastRefill = lastRefill;
        }
    }

    private final Map<UUID, PlayerData> data = new HashMap<>();
    private final int maxMistakes = 3;
    private final int refillHours;

    private final File file;
    private final Gson gson = new Gson();

    public MistakeTracker() {
        file = new File(RuleQuiz.getInstance().getDataFolder(), "mistakes.json");
        this.refillHours = RuleQuiz.getInstance().getConfig().getInt("refill-hours", 6);
        load();
    }

    public int getMistakes(UUID uuid) {
        applyRefill(uuid);
        return data.getOrDefault(uuid, new PlayerData(maxMistakes, System.currentTimeMillis())).mistakes;
    }

    public void setMistakes(UUID uuid, int amount) {
        PlayerData pd = data.getOrDefault(uuid, new PlayerData(maxMistakes, System.currentTimeMillis()));
        pd.mistakes = Math.min(amount, maxMistakes);
        data.put(uuid, pd);
        save();
    }

    public void addMistake(UUID uuid, int amount) {
        PlayerData pd = data.getOrDefault(uuid, new PlayerData(maxMistakes, System.currentTimeMillis()));
        pd.mistakes = Math.min(pd.mistakes + amount, maxMistakes);
        data.put(uuid, pd);
        save();
    }

    public boolean loseMistake(UUID uuid) {
        applyRefill(uuid);
        PlayerData pd = data.getOrDefault(uuid, new PlayerData(maxMistakes, System.currentTimeMillis()));
        if (pd.mistakes <= 0) return false;
        pd.mistakes--;
        data.put(uuid, pd);
        save();
        return true;
    }

    private void applyRefill(UUID uuid) {
        PlayerData pd = data.getOrDefault(uuid, new PlayerData(maxMistakes, System.currentTimeMillis()));
        long now = System.currentTimeMillis();

        long millisBetweenRefills = refillHours * 60L * 60L * 1000L;
        long elapsed = now - pd.lastRefill;

        int refillCount = (int)(elapsed / millisBetweenRefills);
        if (refillCount > 0) {
            pd.mistakes = Math.min(pd.mistakes + refillCount, maxMistakes);
            pd.lastRefill += refillCount * millisBetweenRefills;
            data.put(uuid, pd);
            save();
        }
    }

    private void load() {
        if (!file.exists()) {
            save(); // create empty file
            return;
        }

        try (FileReader reader = new FileReader(file)) {
            Type type = new TypeToken<Map<String, PlayerData>>() {}.getType();
            Map<String, PlayerData> loaded = gson.fromJson(reader, type);
            if (loaded != null) {
                loaded.forEach((key, value) -> {
                    try {
                        data.put(UUID.fromString(key), value);
                    } catch (IllegalArgumentException e) {
                        RuleQuiz.getInstance().getLogger().warning("Invalid UUID: " + key);
                    }
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void save() {
        Map<String, PlayerData> toSave = new HashMap<>();
        data.forEach((uuid, value) -> toSave.put(uuid.toString(), value));

        try (FileWriter writer = new FileWriter(file)) {
            gson.toJson(toSave, writer);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public String getTimeUntilNextRefill(UUID uuid) {
        PlayerData pd = data.getOrDefault(uuid, new PlayerData(maxMistakes, System.currentTimeMillis()));
        long now = System.currentTimeMillis();
        long millisBetweenRefills = refillHours * 60L * 60L * 1000L;
        long elapsed = now - pd.lastRefill;

        if (elapsed >= millisBetweenRefills) return "0h 0m";

        long remainingMillis = millisBetweenRefills - elapsed;
        long totalMinutes = (remainingMillis + 59999) / (1000 * 60); // round up

        long hours = totalMinutes / 60;
        long minutes = totalMinutes % 60;

        return hours + "h " + minutes + "m";
    }
}
