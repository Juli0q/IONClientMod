package de.ionnetwork.client.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The keystrokes widget: W over A S D, the two mouse buttons under them and the jump bar below,
 * each a translucent box that turns light while its key is held. The mouse buttons and the jump bar
 * can be left out.
 */
public final class Keystrokes {

    /** The keys shown; each version reads its own binding for them. */
    public enum Key {
        FORWARD, LEFT, BACK, RIGHT, ATTACK, USE, JUMP
    }

    /** One key's box, relative to the widget's top-left corner. */
    public static final class Box {
        public final Key key;
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        Box(Key key, int x, int y, int width, int height) {
            this.key = key;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }

    private static final int KEY = 18;
    private static final int GAP = 2;
    private static final int STEP = KEY + GAP;
    private static final int JUMP_HEIGHT = 10;

    public static final int WIDTH = 3 * KEY + 2 * GAP;

    public static final int UP_FILL = 0x80000000;
    public static final int DOWN_FILL = 0xB0FFFFFF;
    public static final int UP_TEXT = 0xFFFFFFFF;
    public static final int DOWN_TEXT = 0xFF000000;
    /** The line drawn in the jump bar instead of a name. */
    public static final int JUMP_LINE_WIDTH = 22;

    private static final List<Box> ALL = build(true, true);
    private static final List<Box> WITHOUT_JUMP = build(true, false);
    private static final List<Box> WITHOUT_MOUSE = build(false, true);
    private static final List<Box> MOVEMENT_ONLY = build(false, false);

    private static List<Box> build(boolean mouse, boolean jump) {
        int half = (WIDTH - GAP) / 2;
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Box(Key.FORWARD, STEP, 0, KEY, KEY));
        boxes.add(new Box(Key.LEFT, 0, STEP, KEY, KEY));
        boxes.add(new Box(Key.BACK, STEP, STEP, KEY, KEY));
        boxes.add(new Box(Key.RIGHT, 2 * STEP, STEP, KEY, KEY));
        if (mouse) {
            boxes.add(new Box(Key.ATTACK, 0, 2 * STEP, half, KEY));
            boxes.add(new Box(Key.USE, half + GAP, 2 * STEP, WIDTH - half - GAP, KEY));
        }
        if (jump) {
            boxes.add(new Box(Key.JUMP, 0, (mouse ? 3 : 2) * STEP, WIDTH, JUMP_HEIGHT));
        }
        return Collections.unmodifiableList(boxes);
    }

    /** The boxes to draw, for the parts the player left in. */
    public static List<Box> boxes() {
        boolean mouse = !"off".equals(HudLayout.option(HudWidget.KEYSTROKES, HudOption.MOUSE));
        boolean jump = HudLayout.isOn(HudWidget.KEYSTROKES, HudOption.JUMP);
        return mouse ? jump ? ALL : WITHOUT_JUMP : jump ? WITHOUT_MOUSE : MOVEMENT_ONLY;
    }

    public static int height(List<Box> boxes) {
        Box last = boxes.get(boxes.size() - 1);
        return last.y + last.height;
    }

    private Keystrokes() {
    }

    /**
     * What a box says: the mouse buttons by their usual short names or the clicks per second, a
     * movement key by the name of whatever it is bound to (cut to fit), and nothing for jump, which
     * gets a line.
     *
     * @param leftClicks  the attack button's clicks per second
     * @param rightClicks the use button's
     */
    public static String label(Key key, String boundKeyName, int leftClicks, int rightClicks) {
        switch (key) {
            case ATTACK:
                return mouse("LMB", leftClicks);
            case USE:
                return mouse("RMB", rightClicks);
            case JUMP:
                return null;
            default:
                String name = boundKeyName == null ? "" : boundKeyName.trim().toUpperCase(Locale.ROOT);
                return name.length() > 2 ? name.substring(0, 2) : name;
        }
    }

    private static String mouse(String name, int clicks) {
        return clicks > 0 && "clicks".equals(HudLayout.option(HudWidget.KEYSTROKES, HudOption.MOUSE)) ? String.valueOf(clicks) : name;
    }
}
