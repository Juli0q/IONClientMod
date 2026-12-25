package de.ionnetwork.client.chat;

import de.ionnetwork.client.IonRgbText;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The chat and tab list additions' rules, shared by both versions: what a timestamp and a repeat
 * count look like, when two messages are the same, where a message names the player, and how a
 * ping is written. Each version applies them to its own chat components.
 */
public final class IonChatRules {

    /** The colour code (after §) of timestamps and repeat counts. */
    public static final char QUIET_COLOR = '7';
    /** The colour code (after §) the player's own name is shown in. */
    public static final char MENTION_COLOR = 'e';
    /** What the action bar says after a right click copied a message. */
    public static final String COPIED = "Copied chat message";

    private static final Pattern TIMESTAMP = Pattern.compile("^\\[\\d{2}:\\d{2}\\] ");
    private static final Pattern REPEATS = Pattern.compile(" \\[x\\d+\\]$");
    /** A message echoed back by the server within this long is the player's own. */
    private static final long ECHO_MILLIS = 5000;

    private IonChatRules() {
    }

    /** "[14:05] ", the local time a message arrived. */
    public static String timestamp(long nowMillis) {
        LocalTime time = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalTime();
        return String.format(Locale.ROOT, "[%02d:%02d] ", time.getHour(), time.getMinute());
    }

    /** " [x3]", after a message that came {@code count} times in a row. */
    public static String repeats(int count) {
        return " [x" + count + "]";
    }

    /** A message's own text, without the timestamp and repeat count this mod may have put around it. */
    public static String undecorate(String plain) {
        return REPEATS.matcher(TIMESTAMP.matcher(plain).replaceFirst("")).replaceFirst("");
    }

    /** Counts how often the same message arrived in a row. */
    public static final class Repeats {
        private String last;
        private int count;

        /** How many times in a row {@code message} has now arrived: 1 for a new one. */
        public int next(String message) {
            if (message.equals(last)) {
                return ++count;
            }
            last = message;
            count = 1;
            return 1;
        }

        public void reset() {
            last = null;
            count = 0;
        }
    }

    /**
     * Where {@code text} names the player: each {@code [start, end)} of {@code name} standing alone,
     * in any case, not as part of a longer name ("Alex" is not named in "Alex_2").
     */
    public static List<int[]> mentions(String text, String name) {
        List<int[]> found = new ArrayList<>();
        if (text == null || name == null || name.isEmpty()) {
            return found;
        }
        String haystack = text.toLowerCase(Locale.ROOT);
        String needle = name.toLowerCase(Locale.ROOT);
        int from = 0;
        while (true) {
            int at = haystack.indexOf(needle, from);
            if (at < 0) {
                return found;
            }
            int end = at + needle.length();
            boolean startsAlone = at == 0 || !nameChar(haystack.charAt(at - 1));
            boolean endsAlone = end == haystack.length() || !nameChar(haystack.charAt(end));
            if (startsAlone && endsAlone) {
                found.add(new int[] {at, end});
            }
            from = end;
        }
    }

    /**
     * 1.8.9's chat text carries its colours as § codes inside the text. Puts the mention colour
     * around each place {@code raw} names the player and, after the name, brings back what applied
     * before it: {@code restore} (the codes of the component's own style) and the codes the text
     * itself had set by then. Answers {@code raw} itself when it does not name the player.
     */
    public static String markLegacy(String raw, String name, String restore) {
        StringBuilder plain = new StringBuilder(raw.length());
        int[] rawIndex = new int[raw.length() + 1];
        for (int i = 0; i < raw.length(); i++) {
            if (raw.charAt(i) == '\u00a7' && i + 1 < raw.length()) {
                i++;
                continue;
            }
            rawIndex[plain.length()] = i;
            plain.append(raw.charAt(i));
        }
        rawIndex[plain.length()] = raw.length();
        List<int[]> found = mentions(plain.toString(), name);
        if (found.isEmpty()) {
            return raw;
        }
        StringBuilder out = new StringBuilder(raw.length() + found.size() * 8);
        int copied = 0;
        for (int[] range : found) {
            int start = rawIndex[range[0]];
            // The end is just after the name's last character, before any codes that follow it.
            int end = rawIndex[range[1] - 1] + 1;
            out.append(raw, copied, start).append('\u00a7').append(MENTION_COLOR).append(raw, start, end)
                    .append("\u00a7r").append(restore).append(activeCodes(raw, end));
            copied = end;
        }
        return out.append(raw, copied, raw.length()).toString();
    }

    /** The § codes in force at {@code end}: the last colour (which clears the styles before it) and the styles since. */
    private static String activeCodes(String raw, int end) {
        StringBuilder active = new StringBuilder();
        for (int i = 0; i + 1 < end; i++) {
            if (raw.charAt(i) != '\u00a7') {
                continue;
            }
            if (i + IonRgbText.CODE_LENGTH <= end && IonRgbText.colorAt(raw, i) >= 0) {
                active.setLength(0);
                active.append(raw, i, i + IonRgbText.CODE_LENGTH);
                i += IonRgbText.CODE_LENGTH - 1;
                continue;
            }
            char code = Character.toLowerCase(raw.charAt(++i));
            if (code == 'r') {
                active.setLength(0);
            } else if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                active.setLength(0);
                active.append('\u00a7').append(code);
            } else if (code >= 'k' && code <= 'o') {
                active.append('\u00a7').append(code);
            }
        }
        return active.toString();
    }

    private static boolean nameChar(char c) {
        return c == '_' || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }

    /**
     * Remembers what the player just sent, so the server's echo of it ("&lt;Alex&gt; hi") is not
     * taken for someone else naming them.
     */
    public static final class Echo {
        private String sent;
        private long sentAt;

        public synchronized void sent(String message, long nowMillis) {
            String trimmed = message == null ? "" : message.trim();
            if (!trimmed.isEmpty() && !trimmed.startsWith("/")) {
                sent = trimmed;
                sentAt = nowMillis;
            }
        }

        /** Whether {@code text} is the echo of the last sent message; the echo is used up by it. */
        public synchronized boolean own(String text, long nowMillis) {
            if (sent == null || nowMillis - sentAt > ECHO_MILLIS || text == null || !text.contains(sent)) {
                return false;
            }
            sent = null;
            return true;
        }
    }

    /** A ping as the tab list shows it in place of the bars. */
    public static String pingText(int millis) {
        return millis < 0 ? "?" : String.valueOf(Math.min(millis, 9999));
    }

    /** The colour of that number, by the same steps vanilla picks its bars with. */
    public static int pingColor(int millis) {
        if (millis < 0) {
            return 0xFFAAAAAA;
        }
        if (millis < 150) {
            return 0xFF55FF55;
        }
        if (millis < 300) {
            return 0xFFFFFF55;
        }
        if (millis < 600) {
            return 0xFFFFAA00;
        }
        return 0xFFFF5555;
    }
}
