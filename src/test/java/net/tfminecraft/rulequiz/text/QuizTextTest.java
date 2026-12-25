package net.tfminecraft.rulequiz.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

class QuizTextTest {

    private static final LegacyComponentSerializer HEX =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void valuesKeepTheirColourInsideAReply() {
        Component text = QuizText.error("Next attempt in <val><time></val>.", QuizText.arg("time", "1h 5m"));
        assertEquals("&#e8706aNext attempt in &f1h 5m&#e8706a.", HEX.serialize(text));
    }

    @Test
    void valuesAreNeverReadAsTags() {
        assertEquals("No player named <error>x", plain(
                QuizText.error("No player named <name>", QuizText.arg("name", "<error>x"))));
    }

    @Test
    void questionsUseThePromptColourAndHighlightWords() {
        assertEquals("&#d6cf69When are you &#e8706anot&#d6cf69 allowed to?",
                HEX.serialize(QuizText.question("When are you <error>not</error> allowed to?")));
    }

    @Test
    void oldSectionSignQuestionsStillWork() {
        Component text = QuizText.question("§eWhen are you §cNOT §eallowed to?");
        assertEquals("When are you NOT allowed to?", plain(text));
        assertTrue(HEX.serialize(text).startsWith("&eWhen"));
    }

    @Test
    void unknownTagsInAQuestionStayVisible() {
        assertEquals("What does /msg <player> do?", plain(QuizText.question("What does /msg <player> do?")));
    }

    @Test
    void staffRepliesNameThePlugin() {
        assertEquals("[RuleQuiz] Done", plain(QuizText.staff("Done")));
        assertFalse(plain(QuizText.info("Done")).contains("RuleQuiz"));
    }

    @Test
    void rankNameHidesThePermissionNode() {
        assertEquals("Commoner", QuizText.rankName("group.commoner"));
        assertEquals("Trial helper", QuizText.rankName("group.trial_helper"));
        assertEquals("", QuizText.rankName("some.permission"));
        assertEquals("", QuizText.rankName("group."));
    }
}
