package de.ionnetwork.client.hud;

import java.util.List;

/**
 * Dragging widgets in the layout editor. The editor hands in the boxes its last frame drew; a
 * press picks the one under the mouse, and every move puts it where the mouse took it. A press that
 * is let go without moving is a click, which opens the widget's settings.
 */
public final class HudDrag {

    /** Where a widget was drawn in the last frame. */
    public static final class Box {
        public final HudWidget widget;
        public final int x;
        public final int y;
        public final int width;
        public final int height;

        public Box(HudWidget widget, int x, int y, int width, int height) {
            this.widget = widget;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        public boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    /** How far the mouse moves, in GUI pixels, before a press becomes a drag. */
    private static final int CLICK_SLACK = 3;

    private Box held;
    private int grabX;
    private int grabY;
    private boolean moved;

    /** Whether a widget is on the move, not just pressed. */
    public boolean dragging() {
        return held != null && moved;
    }

    /** The widget being pressed or dragged, or null. */
    public HudWidget held() {
        return held == null ? null : held.widget;
    }

    /** The box under the mouse, the one drawn last (on top) first; null when there is none. */
    public static Box at(List<Box> boxes, int mouseX, int mouseY) {
        for (int i = boxes.size() - 1; i >= 0; i--) {
            if (boxes.get(i).contains(mouseX, mouseY)) {
                return boxes.get(i);
            }
        }
        return null;
    }

    public boolean press(List<Box> boxes, int mouseX, int mouseY) {
        held = at(boxes, mouseX, mouseY);
        if (held == null) {
            return false;
        }
        grabX = mouseX - held.x;
        grabY = mouseY - held.y;
        moved = false;
        return true;
    }

    /**
     * @param boxes where the last frame drew the widgets, for the held one to line up with
     * @param free leaves it exactly where the mouse is, without lining it up with anything
     */
    public void move(List<Box> boxes, int mouseX, int mouseY, int screenWidth, int screenHeight, boolean free) {
        if (held == null) {
            return;
        }
        if (!moved && Math.abs(mouseX - grabX - held.x) < CLICK_SLACK && Math.abs(mouseY - grabY - held.y) < CLICK_SLACK) {
            return;
        }
        moved = true;
        int x = mouseX - grabX;
        int y = mouseY - grabY;
        int[] to = free ? HudLayout.keepOnScreen(x, y, held.width, held.height, screenWidth, screenHeight)
                : HudLayout.snap(held.widget, x, y, held.width, held.height, screenWidth, screenHeight, boxes);
        HudLayout.drop(held.widget, to[0], to[1], held.width, held.height, screenWidth, screenHeight);
    }

    /** Lets go. Answers the widget when it was clicked, null when it was dragged or there was none. */
    public HudWidget release() {
        HudWidget clicked = held == null || moved ? null : held.widget;
        held = null;
        return clicked;
    }
}
