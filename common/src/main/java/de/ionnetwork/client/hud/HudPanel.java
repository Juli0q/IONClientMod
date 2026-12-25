package de.ionnetwork.client.hud;

/**
 * The panel with one widget's settings, which the layout editor opens beside the widget: its name,
 * then a column of buttons. It stays where it opened while the settings change the widget's size,
 * so the buttons do not move away from the mouse.
 */
public final class HudPanel {

    public static final int FILL = 0xE0101010;
    private static final int PADDING = 5;
    private static final int TITLE_HEIGHT = 13;
    private static final int BUTTON_WIDTH = 150;
    private static final int BUTTON_STEP = 22;
    /** The gap to the widget. */
    private static final int GAP = 6;

    public final int x;
    public final int y;
    public final int width;
    public final int height;

    /** Right of the widget, left of it where that does not fit, always whole on the screen. */
    public HudPanel(HudDrag.Box widget, int buttons, int screenWidth, int screenHeight) {
        width = BUTTON_WIDTH + 2 * PADDING;
        height = PADDING + TITLE_HEIGHT + buttons * BUTTON_STEP - (BUTTON_STEP - 20) + PADDING;
        int right = widget.x + widget.width + GAP;
        int beside = right + width <= screenWidth ? right : widget.x - GAP - width;
        x = Math.max(0, Math.min(beside, screenWidth - width));
        y = Math.max(0, Math.min(widget.y - 2, screenHeight - height));
    }

    public int titleY() {
        return y + PADDING;
    }

    public int buttonX() {
        return x + PADDING;
    }

    public int buttonY(int index) {
        return y + PADDING + TITLE_HEIGHT + index * BUTTON_STEP;
    }

    public int buttonWidth() {
        return BUTTON_WIDTH;
    }

    public boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
