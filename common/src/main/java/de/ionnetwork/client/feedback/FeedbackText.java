package de.ionnetwork.client.feedback;

/** Small text helpers shared by both versions. */
public final class FeedbackText {

    private FeedbackText() {
    }

    /** Drops Minecraft's § formatting codes. */
    public static String plain(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("(?i)§[0-9a-fk-or]", "");
    }

    public static String clip(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() > max ? text.substring(0, max) + "…" : text;
    }

    /** "3 min ago", "2 h ago", for a millisecond age. */
    public static String age(long millis) {
        long s = Math.max(0, millis / 1000);
        if (s < 60) {
            return "just now";
        }
        if (s < 3600) {
            return (s / 60) + " min ago";
        }
        if (s < 86400) {
            return (s / 3600) + " h ago";
        }
        return (s / 86400) + " d ago";
    }
}
