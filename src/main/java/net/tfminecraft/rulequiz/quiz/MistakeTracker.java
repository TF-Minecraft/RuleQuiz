package net.tfminecraft.rulequiz.quiz;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Tracks how many mistakes each player has left. A strike is one used mistake,
 * so strikes = max mistakes - mistakes left. Used mistakes refill one at a time,
 * every refill period, counted from when the player first drops below the max.
 */
public class MistakeTracker {

    private final Map<UUID, PlayerData> data = new HashMap<>();
    private final int maxMistakes;
    private final long refillMillis;
    private final File file;
    private final LongSupplier clock;
    private final Logger logger;
    private final Gson gson = new Gson();

    public MistakeTracker(File file, int maxMistakes, int refillHours, LongSupplier clock, Logger logger) {
        this.file = file;
        this.maxMistakes = Math.max(1, maxMistakes);
        this.refillMillis = Math.max(1, refillHours) * 60L * 60L * 1000L;
        this.clock = clock;
        this.logger = logger;
        load();
    }

    public int getMaxMistakes() {
        return maxMistakes;
    }

    /** Mistakes the player may still make before failing. */
    public int getMistakes(UUID uuid) {
        applyRefill(uuid);
        PlayerData pd = data.get(uuid);
        return pd == null ? maxMistakes : Math.min(pd.mistakes, maxMistakes);
    }

    public int getStrikes(UUID uuid) {
        return maxMistakes - getMistakes(uuid);
    }

    public void setMistakes(UUID uuid, int amount) {
        applyRefill(uuid);
        store(uuid, amount);
    }

    public void setStrikes(UUID uuid, int strikes) {
        setMistakes(uuid, maxMistakes - strikes);
    }

    /** Adds strikes (negative values take them away). Returns the new strike count. */
    public int addStrikes(UUID uuid, int strikes) {
        setStrikes(uuid, getStrikes(uuid) + strikes);
        return getStrikes(uuid);
    }

    /** Uses up one mistake. Returns false when the player had none left. */
    public boolean loseMistake(UUID uuid) {
        int left = getMistakes(uuid);
        if (left <= 0) return false;
        store(uuid, left - 1);
        return true;
    }

    /** Clears all strikes. */
    public void reset(UUID uuid) {
        if (data.remove(uuid) != null) save();
    }

    public String getTimeUntilNextRefill(UUID uuid) {
        applyRefill(uuid);
        PlayerData pd = data.get(uuid);
        if (pd == null || pd.mistakes >= maxMistakes) return "0h 0m";
        long remainingMillis = Math.max(0, refillMillis - (clock.getAsLong() - pd.lastRefill));
        long totalMinutes = (remainingMillis + 59_999L) / 60_000L;
        return (totalMinutes / 60) + "h " + (totalMinutes % 60) + "m";
    }

    private void store(UUID uuid, int amount) {
        int clamped = Math.max(0, Math.min(amount, maxMistakes));
        PlayerData pd = data.get(uuid);
        int before = pd == null ? maxMistakes : Math.min(pd.mistakes, maxMistakes);
        if (pd == null) {
            pd = new PlayerData(maxMistakes, clock.getAsLong());
            data.put(uuid, pd);
        }
        // The refill timer starts when the player first drops below the max.
        if (before >= maxMistakes && clamped < maxMistakes) {
            pd.lastRefill = clock.getAsLong();
        }
        pd.mistakes = clamped;
        save();
    }

    private void applyRefill(UUID uuid) {
        PlayerData pd = data.get(uuid);
        if (pd == null || pd.mistakes >= maxMistakes) return;
        long elapsed = clock.getAsLong() - pd.lastRefill;
        int refillCount = (int) Math.min(Integer.MAX_VALUE, Math.max(0, elapsed / refillMillis));
        if (refillCount <= 0) return;
        pd.mistakes = (int) Math.min((long) pd.mistakes + refillCount, maxMistakes);
        pd.lastRefill += refillCount * refillMillis;
        save();
    }

    private void load() {
        if (!file.exists()) return;
        try (FileReader reader = new FileReader(file)) {
            Type type = new TypeToken<Map<String, PlayerData>>() {}.getType();
            Map<String, PlayerData> loaded = gson.fromJson(reader, type);
            if (loaded == null) return;
            loaded.forEach((key, value) -> {
                try {
                    if (value != null) data.put(UUID.fromString(key), value);
                } catch (IllegalArgumentException e) {
                    logger.warning("Invalid UUID: " + key);
                }
            });
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Could not read " + file, e);
            keepUnreadableFile();
        }
    }

    /** Moves the file aside for a manual repair. Unlike a copy, that also works when it cannot be opened. */
    private void keepUnreadableFile() {
        Path kept = file.toPath().resolveSibling(file.getName() + ".unreadable-" + clock.getAsLong());
        try {
            Files.move(file.toPath(), kept);
            logger.severe("Kept it as " + kept + " and started without strikes");
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Could not move " + file + " aside", e);
        }
    }

    private void save() {
        Map<String, PlayerData> toSave = new HashMap<>();
        data.forEach((uuid, value) -> toSave.put(uuid.toString(), value));
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        // Written beside the real file first: a crash halfway must not lose every record.
        File temp = new File(parent, file.getName() + ".tmp");
        try {
            try (FileWriter writer = new FileWriter(temp)) {
                gson.toJson(toSave, writer);
            }
            replace(temp.toPath(), file.toPath());
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Could not write " + file, e);
        }
    }

    private static void replace(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static class PlayerData {
        int mistakes;
        long lastRefill;

        PlayerData(int mistakes, long lastRefill) {
            this.mistakes = mistakes;
            this.lastRefill = lastRefill;
        }
    }
}
