package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBrand;

import java.util.ArrayList;
import java.util.List;

/**
 * The wording of the text widgets. Every line is a label and a value, drawn as "Label: value" with
 * vanilla's text shadow: the label in the network's periwinkle, the value in white.
 */
public final class HudText {

    public static final int LABEL_COLOR = 0xFF9D9DF2;
    public static final int VALUE_COLOR = IonBrand.WHITE;
    /** A text line's height, the font's nine pixels and one of spacing, as in the debug screen. */
    public static final int LINE_HEIGHT = 10;
    public static final String SEPARATOR = ": ";

    private HudText() {
    }

    /** One line of a text widget. */
    public static final class Line {
        public final String label;
        public final String value;

        Line(String label, String value) {
            this.label = label;
            this.value = value;
        }

        /** The label as drawn, with its separator. */
        public String prefix() {
            return label + SEPARATOR;
        }
    }

    public static Line fps(int fps) {
        return new Line("FPS", String.valueOf(fps));
    }

    /** {@code millis} below zero is a ping the server has not reported yet. */
    public static Line ping(int millis) {
        return new Line("Ping", millis < 0 ? "?" : millis + " ms");
    }

    public static Line cps(int left, int right) {
        return new Line("CPS", left + " | " + right);
    }

    /** The block the player stands in and the way they look, as the debug screen names them. */
    public static List<Line> coords(double x, double y, double z, float yaw) {
        List<Line> lines = new ArrayList<>(2);
        lines.add(new Line("XYZ", floor(x) + " " + floor(y) + " " + floor(z)));
        lines.add(new Line("Facing", facing(yaw)));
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
            lines.add(new Line("Sprint", "Toggled"));
        }
        if (sneak) {
            lines.add(new Line("Sneak", "Toggled"));
        }
        return lines;
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
