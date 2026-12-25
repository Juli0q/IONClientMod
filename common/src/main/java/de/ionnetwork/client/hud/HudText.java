package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;
import de.ionnetwork.client.IonGameInfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The wording of the text widgets, drawn with vanilla's text shadow: "Label: value", or in the short
 * style "value label", the label in the network's periwinkle, the value in white.
 */
public final class HudText {

    public static final int LABEL_COLOR = 0xFF9D9DF2;
    public static final int VALUE_COLOR = IonBrand.WHITE;
    /** A text line's height, the font's nine pixels and one of spacing, as in the debug screen. */
    public static final int LINE_HEIGHT = 10;
    /** The room around the text when it has a background. */
    public static final int PADDING = 3;
    public static final int BACKGROUND_FILL = Keystrokes.UP_FILL;

    /** The longest the list of events gets. */
    static final int MOST_EVENTS = 5;

    private HudText() {
    }

    /** One line of a text widget: the value, with the label before or after it. */
    public static final class Line {
        public final String prefix;
        public final String value;
        public final String suffix;

        Line(String prefix, String value, String suffix) {
            this.prefix = prefix;
            this.value = value;
            this.suffix = suffix;
        }

        static Line labelled(String label, String value) {
            return new Line(label + ": ", value, "");
        }
    }

    private static boolean shortStyle(HudWidget widget) {
        return "short".equals(HudLayout.option(widget, HudOption.STYLE));
    }

    /** The room to leave on every side of a widget's text, which its background fills; 0 without one. */
    public static int padding(HudWidget widget) {
        return HudLayout.isOn(widget, HudOption.BACKGROUND) ? PADDING : 0;
    }

    public static Line fps(int fps) {
        String value = String.valueOf(fps);
        return shortStyle(HudWidget.FPS) ? new Line("", value, " FPS") : Line.labelled("FPS", value);
    }

    /** {@code millis} below zero is a ping the server has not reported yet. */
    public static Line ping(int millis) {
        String value = millis < 0 ? "?" : String.valueOf(millis);
        return shortStyle(HudWidget.PING) ? new Line("", value, " ms") : Line.labelled("Ping", millis < 0 ? value : value + " ms");
    }

    public static Line cps(int left, int right) {
        boolean both = "both".equals(HudLayout.option(HudWidget.CPS, HudOption.CPS_BUTTONS));
        String value = both ? left + " | " + right : String.valueOf(left);
        return shortStyle(HudWidget.CPS) ? new Line("", value, " CPS") : Line.labelled("CPS", value);
    }

    /**
     * {@code lines}, or in the layout editor the widget's name where its settings leave none: it has to
     * stay in sight there to be clicked and set up again.
     */
    public static List<Line> orName(HudWidget widget, List<Line> lines, boolean editing) {
        return lines.isEmpty() && editing ? Collections.singletonList(new Line("", widget.label, "")) : lines;
    }

    /** The block the player stands in and the way they look, as the debug screen names them; one line when short. */
    public static List<Line> coords(double x, double y, double z, float yaw) {
        List<Line> lines = new ArrayList<>(2);
        String position = floor(x) + " " + floor(y) + " " + floor(z);
        boolean located = HudLayout.isOn(HudWidget.COORDS, HudOption.POSITION);
        boolean facing = HudLayout.isOn(HudWidget.COORDS, HudOption.FACING);
        if (shortStyle(HudWidget.COORDS)) {
            String way = facing(yaw).substring(0, 1);
            if (located) {
                lines.add(new Line("", position, facing ? " " + way : ""));
            } else if (facing) {
                lines.add(new Line("", way, ""));
            }
            return lines;
        }
        if (located) {
            lines.add(Line.labelled("XYZ", position));
        }
        if (facing) {
            lines.add(Line.labelled("Facing", facing(yaw)));
        }
        return lines;
    }

    /** Minecraft's yaw: 0 looks south (+Z), 90 west (-X), 180 north (-Z), 270 east (+X). */
    static String facing(float yaw) {
        int quarter = Math.floorMod((int) Math.floor(yaw / 90.0 + 0.5), 4);
        switch (quarter) {
            case 0:
                return "South (+Z)";
            case 1:
                return "West (-X)";
            case 2:
                return "North (-Z)";
            default:
                return "East (+X)";
        }
    }

    /** What Toggle Sprint and Toggle Sneak hold right now; empty when they hold nothing. */
    public static List<Line> toggled(boolean sprint, boolean sneak) {
        List<Line> lines = new ArrayList<>(2);
        if (sprint && HudLayout.isOn(HudWidget.SPRINT, HudOption.SPRINT_LINE)) {
            lines.add(Line.labelled("Sprint", "Toggled"));
        }
        if (sneak && HudLayout.isOn(HudWidget.SPRINT, HudOption.SNEAK_LINE)) {
            lines.add(Line.labelled("Sneak", "Toggled"));
        }
        return lines;
    }

    /**
     * The round's next event, or the next few; empty where the server names none.
     *
     * @param editing in the layout editor, where there is always something to see
     */
    public static List<Line> events(long now, boolean editing) {
        int most = mostEvents();
        List<Line> lines = new ArrayList<>(most);
        for (IonGameInfo.Event event : IonGameInfo.events(now)) {
            if (lines.size() == most) {
                break;
            }
            lines.add(Line.labelled(event.label, timeLeft(event.millisLeft)));
        }
        if (lines.isEmpty() && editing) {
            lines.add(Line.labelled("Gold", "24s"));
            if (most > 1) {
                lines.add(Line.labelled("Diamond", "1:10"));
            }
        }
        return lines;
    }

    private static int mostEvents() {
        switch (HudLayout.option(HudWidget.EVENTS, HudOption.EVENTS_SHOWN)) {
            case "2":
                return 2;
            case "3":
                return 3;
            case "list":
                return MOST_EVENTS;
            default:
                return 1;
        }
    }

    /**
     * How the player's shots go in this round; empty outside one.
     *
     * @param editing in the layout editor, where there is always something to see
     */
    public static List<Line> bowStats(boolean editing) {
        IonGameInfo.Stats stats = IonGameInfo.stats();
        if (stats == null) {
            return editing ? bowStats(17, 40, 3, 41.2) : new ArrayList<>();
        }
        return bowStats(stats.hits, stats.shots, stats.streak, stats.longest);
    }

    private static List<Line> bowStats(int hits, int shots, int streak, double longest) {
        List<Line> lines = new ArrayList<>(3);
        String accuracy = HudLayout.option(HudWidget.BOW_STATS, HudOption.ACCURACY);
        if (!"off".equals(accuracy)) {
            lines.add(Line.labelled("Accuracy", shots == 0 ? "-" : accuracy(accuracy, hits, shots)));
        }
        if (HudLayout.isOn(HudWidget.BOW_STATS, HudOption.STREAK)) {
            lines.add(Line.labelled("Streak", String.valueOf(streak)));
        }
        if (HudLayout.isOn(HudWidget.BOW_STATS, HudOption.LONGEST)) {
            lines.add(Line.labelled("Longest", longest <= 0 ? "-" : RoundOverlay.metres(longest)));
        }
        if (lines.isEmpty() || !"short".equals(HudLayout.option(HudWidget.BOW_STATS, HudOption.STATS_STYLE))) {
            return lines;
        }
        StringBuilder values = new StringBuilder();
        for (Line line : lines) {
            values.append(values.length() == 0 ? "" : " | ").append(line.value);
        }
        return Collections.singletonList(new Line("", values.toString(), ""));
    }

    private static String accuracy(String format, int hits, int shots) {
        String percent = Math.round(100.0 * hits / shots) + "%";
        String counted = hits + "/" + shots;
        return "percent".equals(format) ? percent : "shots".equals(format) ? counted : percent + " (" + counted + ")";
    }

    /** "24s", from a minute on "1:24"; a second that has begun counts whole, so it never says 0. */
    static String timeLeft(long millis) {
        long seconds = (millis + 999) / 1000;
        return seconds < 60 ? seconds + "s" : seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
