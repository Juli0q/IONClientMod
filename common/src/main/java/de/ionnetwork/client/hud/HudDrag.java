package de.ionnetwork.client.hud;

import java.util.List;

/**
 * Dragging widgets in the layout editor. The editor hands in the boxes its last frame drew; a
 * press picks the one under the mouse, and every move puts it where the mouse took it.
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

    private Box held;
    private int grabX;
    private int grabY;

    /** The widget being dragged, or null. */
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
        return true;
    }

    public void move(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if (held == null) {
            return;
        }
        int[] to = HudLayout.snap(mouseX - grabX, mouseY - grabY, held.width, held.height, screenWidth, screenHeight);
        HudLayout.drop(held.widget, to[0], to[1], held.width, held.height, screenWidth, screenHeight);
    }

    public void release() {
        held = null;
    }
}
