package de.ionnetwork.client.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which HUD widgets are on, how each is set up and where it sits, kept in the settings file under {@code hud}.
 *
 * <p>A widget the player never moved has no position of its own: it sits at its
 * {@link HudWidget.Home}, and the ones that share the top-left corner stack there without gaps,
 * whichever of them are on. A dragged widget remembers the screen third it was dropped in and its
 * distance from that edge (or from the centre line), so it stays put when the window or the GUI
 * scale changes.
 */
public final class HudLayout {

    /** The gap to the screen edge and between stacked widgets. */
    public static final int MARGIN = 2;
    /** How close, in GUI pixels, a dragged widget snaps to an edge or the centre line. */
    public static final int SNAP = 4;
    /** Between widgets put together: what is between two lines of one widget, so their texts read as one. */
    static final int LINE_GAP = 1;
    /** How far apart two widgets can be and still line up with each other. */
    private static final int NEAR = 12;

    private static final int START = 0;
    private static final int CENTRE = 1;
    private static final int END = 2;

    private static final class Entry {
        volatile boolean on;
        volatile boolean placed;
        volatile int anchorX;
        volatile int anchorY;
        volatile int dx;
        volatile int dy;
        /** The chosen value of each option, by its index; the widget's own options only. */
        final Map<HudOption, Integer> options = new ConcurrentHashMap<>();
    }

    private static final Map<HudWidget, Entry> ENTRIES = new EnumMap<>(HudWidget.class);

    static {
        for (HudWidget widget : HudWidget.values()) {
            ENTRIES.put(widget, new Entry());
        }
    }

    private HudLayout() {
    }

    public static boolean on(HudWidget widget) {
        return ENTRIES.get(widget).on;
    }

    public static void setOn(HudWidget widget, boolean on) {
        ENTRIES.get(widget).on = on;
    }

    /** Whether the player has dragged {@code widget} somewhere, away from its home. */
    public static boolean placed(HudWidget widget) {
        return ENTRIES.get(widget).placed;
    }

    /** Whether any widget is on, so a frame with none costs nothing. */
    public static boolean anyOn() {
        for (Entry entry : ENTRIES.values()) {
            if (entry.on) {
                return true;
            }
        }
        return false;
    }

    /** The value chosen for one of the widget's options, as the settings file names it. */
    public static String option(HudWidget widget, HudOption option) {
        return option.values.get(optionIndex(widget, option));
    }

    /** The same as an index into {@link HudOption#values}. */
    public static int optionIndex(HudWidget widget, HudOption option) {
        Integer index = ENTRIES.get(widget).options.get(option);
        return index == null ? 0 : index;
    }

    public static boolean isOn(HudWidget widget, HudOption option) {
        return "on".equals(option(widget, option));
    }

    public static void setOption(HudWidget widget, HudOption option, int index) {
        ENTRIES.get(widget).options.put(option, index);
    }

    /** How much larger than usual the widget is drawn: 1 at 100%. */
    public static float scale(HudWidget widget) {
        return Integer.parseInt(option(widget, HudOption.SIZE)) / 100.0F;
    }

    /** What {@code length} of the widget's own pixels take up on the screen, rounded up. */
    public static int scaled(HudWidget widget, int length) {
        return (int) Math.ceil(length * scale(widget));
    }

    /** Sets every widget's options back to their defaults. */
    public static void resetOptions() {
        for (Entry entry : ENTRIES.values()) {
            entry.options.clear();
        }
    }

    /** Puts one widget back at its home. */
    public static void resetPosition(HudWidget widget) {
        ENTRIES.get(widget).placed = false;
    }

    /** Puts every widget back at its home. */
    public static void resetPositions() {
        for (Entry entry : ENTRIES.values()) {
            entry.placed = false;
        }
    }

    /**
     * Places one frame's widgets. Ask for them in {@link HudWidget} order: the unmoved ones in the
     * top-left corner take their place in the stack as they are asked for.
     */
    public static final class Placer {
        private final int screenWidth;
        private final int screenHeight;
        private int flowY = MARGIN;

        public Placer(int screenWidth, int screenHeight) {
            this.screenWidth = screenWidth;
            this.screenHeight = screenHeight;
        }

        /**
         * The box on the screen for {@code widget}, which measures {@code width} by {@code height}
         * at 100%. It is drawn from the box's corner, scaled by {@link HudLayout#scale}.
         */
        public HudDrag.Box box(HudWidget widget, int width, int height) {
            return box(widget, width, height, MARGIN, MARGIN);
        }

        /** The same for one of the game's own HUD parts, at home at {@code (homeX, homeY)}. */
        public HudDrag.Box box(HudWidget widget, int width, int height, int homeX, int homeY) {
            int onScreenWidth = scaled(widget, width);
            int onScreenHeight = scaled(widget, height);
            int[] at = place(widget, onScreenWidth, onScreenHeight, homeX, homeY);
            return new HudDrag.Box(widget, at[0], at[1], onScreenWidth, onScreenHeight);
        }

        /** The top-left corner of {@code widget}, {@code width} by {@code height} on the screen. */
        public int[] place(HudWidget widget, int width, int height) {
            return place(widget, width, height, MARGIN, MARGIN);
        }

        /**
         * The same for one of the game's own HUD parts, which sits at {@code (homeX, homeY)} until
         * it is dragged.
         */
        public int[] place(HudWidget widget, int width, int height, int homeX, int homeY) {
            Entry entry = ENTRIES.get(widget);
            int x;
            int y;
            if (entry.placed) {
                x = along(entry.anchorX, entry.dx, width, screenWidth);
                y = along(entry.anchorY, entry.dy, height, screenHeight);
            } else if (widget.home == HudWidget.Home.VANILLA) {
                if (scale(widget) == 1.0F) {
                    return new int[] {homeX, homeY};
                }
                x = homeX;
                y = homeY;
            } else if (widget.home == HudWidget.Home.FLOW) {
                x = MARGIN;
                y = flowY;
                flowY += height + MARGIN;
            } else if (widget.home == HudWidget.Home.TOP_RIGHT) {
                x = screenWidth - width - MARGIN;
                y = MARGIN;
            } else {
                x = screenWidth - width - MARGIN;
                y = (screenHeight - height) / 2;
            }
            return new int[] {clamp(x, width, screenWidth), clamp(y, height, screenHeight)};
        }
    }

    /**
     * Where a widget being dragged to {@code (x, y)} goes: kept on the screen, and pulled onto an
     * edge's margin or the centre line when it comes close.
     */
    public static int[] snap(int x, int y, int width, int height, int screenWidth, int screenHeight) {
        return new int[] {snapAxis(clamp(x, width, screenWidth), width, screenWidth),
                snapAxis(clamp(y, height, screenHeight), height, screenHeight)};
    }

    /**
     * The same among {@code others}, the boxes on the screen: a widget close to one of them is also pulled
     * right below, above or beside it, and in line with its edges. The nearest of all these places wins.
     */
    public static int[] snap(HudWidget widget, int x, int y, int width, int height, int screenWidth, int screenHeight,
                             List<HudDrag.Box> others) {
        int left = clamp(x, width, screenWidth);
        int top = clamp(y, height, screenHeight);
        int[] to = snap(x, y, width, height, screenWidth, screenHeight);
        int offX = to[0] == left ? SNAP + 1 : Math.abs(to[0] - left);
        int offY = to[1] == top ? SNAP + 1 : Math.abs(to[1] - top);
        for (HudDrag.Box other : others) {
            if (other.widget == widget) {
                continue;
            }
            // Two backgrounds touch, so they make one box.
            int gap = HudText.padding(widget) > 0 && HudText.padding(other.widget) > 0 ? 0 : LINE_GAP;
            if (apart(top, height, other.y, other.height) <= NEAR) {
                for (int place : beside(other.x, other.width, width, gap)) {
                    if (Math.abs(place - left) < offX && place == clamp(place, width, screenWidth)) {
                        offX = Math.abs(place - left);
                        to[0] = place;
                    }
                }
            }
            if (apart(left, width, other.x, other.width) <= NEAR) {
                for (int place : beside(other.y, other.height, height, gap)) {
                    if (Math.abs(place - top) < offY && place == clamp(place, height, screenHeight)) {
                        offY = Math.abs(place - top);
                        to[1] = place;
                    }
                }
            }
        }
        return to;
    }

    /** Where something {@code size} long lines up with a neighbour: after it, before it, or edge to edge with it. */
    private static int[] beside(int position, int length, int size, int gap) {
        return new int[] {position + length + gap, position - size - gap, position, position + length - size};
    }

    /** The space between two stretches, negative when they overlap. */
    private static int apart(int a, int aSize, int b, int bSize) {
        return Math.max(a, b) - Math.min(a + aSize, b + bSize);
    }

    static int[] keepOnScreen(int x, int y, int width, int height, int screenWidth, int screenHeight) {
        return new int[] {clamp(x, width, screenWidth), clamp(y, height, screenHeight)};
    }

    /** Remembers {@code (x, y)} as the widget's place, by the screen third its centre is in. */
    public static void drop(HudWidget widget, int x, int y, int width, int height, int screenWidth, int screenHeight) {
        Entry entry = ENTRIES.get(widget);
        entry.anchorX = third(x + width / 2, screenWidth);
        entry.anchorY = third(y + height / 2, screenHeight);
        entry.dx = offset(entry.anchorX, x, width, screenWidth);
        entry.dy = offset(entry.anchorY, y, height, screenHeight);
        entry.placed = true;
    }

    private static int third(int centre, int screen) {
        return centre < screen / 3 ? START : centre > screen - screen / 3 ? END : CENTRE;
    }

    private static int offset(int anchor, int position, int size, int screen) {
        return anchor == START ? position : anchor == END ? screen - size - position : position - (screen - size) / 2;
    }

    private static int along(int anchor, int offset, int size, int screen) {
        return anchor == START ? offset : anchor == END ? screen - size - offset : (screen - size) / 2 + offset;
    }

    private static int clamp(int position, int size, int screen) {
        return Math.max(0, Math.min(position, Math.max(0, screen - size)));
    }

    private static int snapAxis(int position, int size, int screen) {
        int far = screen - size - MARGIN;
        int centre = (screen - size) / 2;
        if (Math.abs(position - MARGIN) <= SNAP) {
            return MARGIN;
        }
        if (far >= 0 && Math.abs(position - far) <= SNAP) {
            return far;
        }
        if (Math.abs(position - centre) <= SNAP) {
            return centre;
        }
        return position;
    }

    // ---- the settings file ------------------------------------------------------------------

    /** Reads the {@code hud} object of the settings file; anything missing keeps its default. */
    public static void read(JsonObject settings) {
        JsonElement hud = settings.get("hud");
        if (hud == null || !hud.isJsonObject()) {
            return;
        }
        for (HudWidget widget : HudWidget.values()) {
            JsonElement saved = hud.getAsJsonObject().get(widget.id);
            if (saved == null || !saved.isJsonObject()) {
                continue;
            }
            JsonObject json = saved.getAsJsonObject();
            Entry entry = ENTRIES.get(widget);
            entry.on = flag(json, "on", entry.on);
            for (HudOption option : widget.options) {
                JsonElement value = json.get(option.id);
                int index = value != null && value.isJsonPrimitive() ? option.values.indexOf(value.getAsString()) : -1;
                if (index >= 0) {
                    entry.options.put(option, index);
                }
            }
            Integer anchorX = number(json, "anchorX");
            Integer anchorY = number(json, "anchorY");
            Integer dx = number(json, "x");
            Integer dy = number(json, "y");
            if (anchorX != null && anchorY != null && dx != null && dy != null
                    && anchorX >= START && anchorX <= END && anchorY >= START && anchorY <= END) {
                entry.anchorX = anchorX;
                entry.anchorY = anchorY;
                entry.dx = dx;
                entry.dy = dy;
                entry.placed = true;
            }
        }
    }

    /** Adds the {@code hud} object to the settings being saved. */
    public static void write(JsonObject settings) {
        JsonObject hud = new JsonObject();
        for (HudWidget widget : HudWidget.values()) {
            Entry entry = ENTRIES.get(widget);
            JsonObject json = new JsonObject();
            json.addProperty("on", entry.on);
            for (HudOption option : widget.options) {
                json.addProperty(option.id, option(widget, option));
            }
            if (entry.placed) {
                json.addProperty("anchorX", entry.anchorX);
                json.addProperty("anchorY", entry.anchorY);
                json.addProperty("x", entry.dx);
                json.addProperty("y", entry.dy);
            }
            hud.add(widget.id, json);
        }
        settings.add("hud", hud);
    }

    private static boolean flag(JsonObject json, String key, boolean fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() : fallback;
    }

    private static Integer number(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsInt() : null;
    }
}
