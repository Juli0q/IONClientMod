package de.ionnetwork.client.hud;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * The keystrokes widget: W over A S D, the two mouse buttons under them and the jump bar below,
 * each a translucent box that turns light while its key is held.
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
    public static final int HEIGHT = 3 * STEP + JUMP_HEIGHT;

    public static final int UP_FILL = 0x80000000;
    public static final int DOWN_FILL = 0xB0FFFFFF;
    public static final int UP_TEXT = 0xFFFFFFFF;
    public static final int DOWN_TEXT = 0xFF000000;
    /** The line drawn in the jump bar instead of a name. */
    public static final int JUMP_LINE_WIDTH = 22;

    public static final List<Box> BOXES;

    static {
        int half = (WIDTH - GAP) / 2;
        List<Box> boxes = new ArrayList<>();
        boxes.add(new Box(Key.FORWARD, STEP, 0, KEY, KEY));
        boxes.add(new Box(Key.LEFT, 0, STEP, KEY, KEY));
        boxes.add(new Box(Key.BACK, STEP, STEP, KEY, KEY));
        boxes.add(new Box(Key.RIGHT, 2 * STEP, STEP, KEY, KEY));
        boxes.add(new Box(Key.ATTACK, 0, 2 * STEP, half, KEY));
        boxes.add(new Box(Key.USE, half + GAP, 2 * STEP, WIDTH - half - GAP, KEY));
        boxes.add(new Box(Key.JUMP, 0, 3 * STEP, WIDTH, JUMP_HEIGHT));
        BOXES = Collections.unmodifiableList(boxes);
    }

    private Keystrokes() {
    }

    /**
     * What a box says: the mouse buttons by their usual short names, a movement key by the name of
     * whatever it is bound to (cut to fit), and nothing for jump, which gets a line.
     */
    public static String label(Key key, String boundKeyName) {
        switch (key) {
            case ATTACK:
                return "LMB";
            case USE:
                return "RMB";
            case JUMP:
                return null;
            default:
                String name = boundKeyName == null ? "" : boundKeyName.trim().toUpperCase(Locale.ROOT);
                return name.length() > 2 ? name.substring(0, 2) : name;
        }
    }
}
