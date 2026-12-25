package de.ionnetwork.client.hud;

/**
 * The armor widget: what is written about each item and where item and note go, for the layout and
 * the durability display the player chose.
 *
 * <p>With durability as a number or in percent, notes stand beside the items (under them in a row).
 * With the bar, or none, there are no notes: a count is drawn over its item, as in an inventory slot.
 */
public final class ArmorLayout {

    private static final int ITEM = 16;
    private static final int NOTE_GAP = 2;
    private static final int LOW_COLOR = 0xFFFF5555;
    private static final int WORN_COLOR = 0xFFFFFF55;

    public final int width;
    public final int height;
    private final boolean row;
    /** How far apart the items are. */
    private final int step;

    /**
     * @param widget     whose Layout setting counts: the armor's, or the resource counter's, which is arranged alike
     * @param noteWidths the drawn width of each item's note, 0 for none
     */
    public ArmorLayout(HudWidget widget, int[] noteWidths) {
        int widest = 0;
        for (int noteWidth : noteWidths) {
            widest = Math.max(widest, noteWidth);
        }
        row = "row".equals(HudLayout.option(widget, HudOption.DIRECTION));
        if (row) {
            int cell = Math.max(ITEM, widest);
            step = cell + NOTE_GAP;
            width = noteWidths.length * step - NOTE_GAP;
            height = ITEM + (widest > 0 ? 9 : 0);
        } else {
            step = ITEM;
            width = ITEM + (widest > 0 ? NOTE_GAP + widest : 0);
            height = noteWidths.length * step;
        }
    }

    public int itemX(int index) {
        return row ? index * step + (step - NOTE_GAP - ITEM) / 2 : 0;
    }

    public int itemY(int index) {
        return row ? 0 : index * step;
    }

    public int noteX(int index, int noteWidth) {
        return row ? index * step + (step - NOTE_GAP - noteWidth + 1) / 2 : ITEM + NOTE_GAP;
    }

    public int noteY(int index) {
        return row ? ITEM + 1 : index * step + 4;
    }

    /** Whether items carry their count, and with the bar their durability, as in an inventory slot. */
    public static boolean slotStyle() {
        return bar() || "off".equals(durability());
    }

    public static boolean bar() {
        return "bar".equals(durability());
    }

    /**
     * What is written beside an item, "" for nothing.
     *
     * @param max the item's durability when new, 0 for one that does not wear
     */
    public static String note(int left, int max, int count) {
        if (slotStyle()) {
            return "";
        }
        if (max <= 0) {
            return count > 1 ? String.valueOf(count) : "";
        }
        return "percent".equals(durability()) ? (int) Math.ceil(left * 100.0 / max) + "%" : String.valueOf(left);
    }

    /** White, yellow from half its durability, red from a fifth. */
    public static int noteColor(int left, int max) {
        if (max <= 0) {
            return HudText.VALUE_COLOR;
        }
        float share = left / (float) max;
        return share <= 0.2F ? LOW_COLOR : share <= 0.5F ? WORN_COLOR : HudText.VALUE_COLOR;
    }

    public static boolean showsHeld() {
        return HudLayout.isOn(HudWidget.ARMOR, HudOption.HELD);
    }

    public static boolean showsArrows(boolean holdingBow, int arrows) {
        String when = HudLayout.option(HudWidget.ARMOR, HudOption.ARROWS);
        return "bow".equals(when) ? holdingBow : "always".equals(when) && (holdingBow || arrows > 0);
    }

    private static String durability() {
        return HudLayout.option(HudWidget.ARMOR, HudOption.DURABILITY);
    }
}
