package net.tfminecraft.rulequiz.text;

import java.util.Locale;
import java.util.Map;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * Colours of every quiz text. The Lobby's TLibs has no shared message system, so the
 * palette lives here, with the same names and values as TLibs' message-style.yml.
 */
public final class QuizText {

    private static final TextColor TEXT = TextColor.color(0xAAAAAA);
    private static final TextColor SUCCESS = TextColor.color(0x87D65C);
    private static final TextColor ERROR = TextColor.color(0xE8706A);
    private static final TextColor PROMPT = TextColor.color(0xD6CF69);
    private static final TextColor STAFF = TextColor.color(0x56CCF2);

    private static final Map<String, TextColor> PALETTE = Map.of(
            "text", TEXT,
            "val", TextColor.color(0xFFFFFF),
            "accent", TextColor.color(0xC9A24F),
            "sep", TextColor.color(0x555555),
            "success", SUCCESS,
            "error", ERROR,
            "warning", PROMPT);

    private static final MiniMessage MINI = MiniMessage.builder().tags(tags()).build();

    private QuizText() {
    }

    private static TagResolver tags() {
        TagResolver.Builder tags = TagResolver.builder()
                .resolver(StandardTags.color())
                .resolver(StandardTags.decorations());
        PALETTE.forEach((name, colour) -> tags.tag(name, Tag.styling(colour)));
        return tags.build();
    }

    /** A value put into a text as plain text: it cannot add colours or clicks. */
    public static TagResolver arg(String name, Object value) {
        return Placeholder.unparsed(name, String.valueOf(value));
    }

    public static Component info(String text, TagResolver... args) {
        return build(TEXT, text, args);
    }

    public static Component success(String text, TagResolver... args) {
        return build(SUCCESS, text, args);
    }

    public static Component error(String text, TagResolver... args) {
        return build(ERROR, text, args);
    }

    public static Component prompt(String text, TagResolver... args) {
        return build(PROMPT, text, args);
    }

    /** Staff replies are the only ones that name the plugin. */
    public static Component staff(String text, TagResolver... args) {
        return build(STAFF, "[RuleQuiz] " + text, args);
    }

    /** A question from config.yml. Older configs with section sign codes keep the colours they set. */
    public static Component question(String text) {
        if (text.indexOf(LegacyComponentSerializer.SECTION_CHAR) >= 0) {
            return wrap(PROMPT, LegacyComponentSerializer.legacySection().deserialize(text));
        }
        return prompt(text);
    }

    /** The rank a group node stands for, such as "Commoner" for "group.commoner"; empty for other nodes. */
    public static String rankName(String node) {
        String prefix = "group.";
        if (!node.toLowerCase(Locale.ROOT).startsWith(prefix) || node.length() == prefix.length()) return "";
        String name = node.substring(prefix.length()).replace('_', ' ').replace('-', ' ');
        return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
    }

    private static Component build(TextColor colour, String text, TagResolver... args) {
        return wrap(colour, MINI.deserialize(text, args));
    }

    private static Component wrap(TextColor colour, Component content) {
        return Component.text().color(colour).append(content).build();
    }
}
