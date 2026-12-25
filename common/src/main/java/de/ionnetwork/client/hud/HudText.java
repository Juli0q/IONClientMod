package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;

import java.util.ArrayList;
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

    /** The block the player stands in and the way they look, as the debug screen names them; one line when short. */
    public static List<Line> coords(double x, double y, double z, float yaw) {
        List<Line> lines = new ArrayList<>(2);
        String position = floor(x) + " " + floor(y) + " " + floor(z);
        boolean facing = HudLayout.isOn(HudWidget.COORDS, HudOption.FACING);
        if (shortStyle(HudWidget.COORDS)) {
            lines.add(new Line("", position, facing ? " " + facing(yaw).charAt(0) : ""));
            return lines;
        }
        lines.add(Line.labelled("XYZ", position));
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
        if (sprint) {
            lines.add(Line.labelled("Sprint", "Toggled"));
        }
        if (sneak) {
            lines.add(Line.labelled("Sneak", "Toggled"));
        }
        return lines;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
