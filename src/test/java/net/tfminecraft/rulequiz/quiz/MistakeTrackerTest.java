package net.tfminecraft.rulequiz.quiz;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MistakeTrackerTest {

    private static final long HOUR = 60L * 60L * 1000L;
    private static final UUID PLAYER = UUID.fromString("bc8e9229-be01-454d-bd51-480a03015410");

    @TempDir
    Path dir;

    private final AtomicLong now = new AtomicLong(1_000_000_000L);
    private File file;
    private MistakeTracker tracker;

    @BeforeEach
    void setUp() {
        file = dir.resolve("mistakes.json").toFile();
        tracker = newTracker();
    }

    private MistakeTracker newTracker() {
        return new MistakeTracker(file, 3, 2, now::get, Logger.getLogger("test"));
    }

    @Test
    void newPlayerHasFullMistakesAndNoStrikes() {
        assertEquals(3, tracker.getMistakes(PLAYER));
        assertEquals(0, tracker.getStrikes(PLAYER));
    }

    @Test
    void loseMistakeStopsAtZero() {
        assertTrue(tracker.loseMistake(PLAYER));
        assertTrue(tracker.loseMistake(PLAYER));
        assertTrue(tracker.loseMistake(PLAYER));
        assertFalse(tracker.loseMistake(PLAYER));
        assertEquals(0, tracker.getMistakes(PLAYER));
        assertEquals(3, tracker.getStrikes(PLAYER));
    }

    @Test
    void strikesGiveTakeAndSetAreClamped() {
        assertEquals(2, tracker.addStrikes(PLAYER, 2));
        assertEquals(3, tracker.addStrikes(PLAYER, 5));
        assertEquals(1, tracker.addStrikes(PLAYER, -2));
        assertEquals(0, tracker.addStrikes(PLAYER, -9));
        tracker.setStrikes(PLAYER, 2);
        assertEquals(1, tracker.getMistakes(PLAYER));
    }

    @Test
    void resetClearsStrikes() {
        tracker.setStrikes(PLAYER, 3);
        tracker.reset(PLAYER);
        assertEquals(0, tracker.getStrikes(PLAYER));
    }

    @Test
    void usedMistakesRefillOnePerPeriod() {
        tracker.setStrikes(PLAYER, 3);
        now.addAndGet(2 * HOUR - 1);
        assertEquals(0, tracker.getMistakes(PLAYER));
        assertEquals("0h 1m", tracker.getTimeUntilNextRefill(PLAYER));
        now.addAndGet(1);
        assertEquals(1, tracker.getMistakes(PLAYER));
        now.addAndGet(10 * HOUR);
        assertEquals(3, tracker.getMistakes(PLAYER));
    }

    @Test
    void refillTimerStartsWhenFirstMistakeIsUsed() {
        tracker.loseMistake(PLAYER);
        tracker.addStrikes(PLAYER, -1);
        // Long idle at full mistakes must not bank a refill for the next mistake.
        now.addAndGet(100 * HOUR);
        tracker.loseMistake(PLAYER);
        assertEquals(2, tracker.getMistakes(PLAYER));
        assertEquals("2h 0m", tracker.getTimeUntilNextRefill(PLAYER));
    }

    @Test
    void strikesPersistAcrossReload() {
        tracker.setStrikes(PLAYER, 2);
        assertEquals(2, newTracker().getStrikes(PLAYER));
    }

    @Test
    void readsAndWritesTheFormatOfEarlierVersions() throws IOException {
        Files.writeString(file.toPath(), "{\"" + PLAYER + "\":{\"mistakes\":1,\"lastRefill\":" + now.get() + "}}");
        tracker = newTracker();
        assertEquals(1, tracker.getMistakes(PLAYER));
        tracker.loseMistake(PLAYER);
        assertEquals("{\"" + PLAYER + "\":{\"mistakes\":0,\"lastRefill\":" + now.get() + "}}",
                Files.readString(file.toPath()));
    }

    @Test
    void savingLeavesOnlyTheRealFile() {
        tracker.loseMistake(PLAYER);
        tracker.loseMistake(PLAYER);
        assertArrayEquals(new String[] {"mistakes.json"}, dir.toFile().list());
    }

    @Test
    void unreadableFileIsMovedAsideBeforeTheNextSave() throws IOException {
        String damaged = "{\"" + PLAYER + "\":{\"mista";
        Files.writeString(file.toPath(), damaged);
        tracker = newTracker();
        tracker.loseMistake(PLAYER);
        assertEquals(1, newTracker().getStrikes(PLAYER));
        assertEquals(damaged, Files.readString(dir.resolve("mistakes.json.unreadable-" + now.get())));
    }
}
