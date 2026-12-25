package de.ionnetwork.client.hud;

/**
 * The sidebar's measurements, taken from vanilla's own drawing so a sidebar this mod draws (moved,
 * mirrored or without its numbers) is the same box, pixel for pixel: a title row, a one-pixel
 * strip, then the lines, nine pixels each, the names two pixels in from the left and the scores
 * ending at the right edge. Mirrored, the scores start at the left and the names end at the right.
 */
public final class SidebarLayout {

    public static final int LINE = 9;
    private static final int INSET = 2;
    /** Vanilla's gap between the sidebar and the screen's right edge. */
    private static final int EDGE = 1;

    private final int content;
    public final int width;
    public final int height;
    private final int lines;

    /**
     * @param scoreWidths the width of each line's score, 0 for a line that shows none
     * @param separatorWidth the width of ": ", which vanilla keeps free between a name and its score
     */
    public SidebarLayout(int titleWidth, int[] nameWidths, int[] scoreWidths, int separatorWidth) {
        int widest = titleWidth;
        for (int i = 0; i < nameWidths.length; i++) {
            widest = Math.max(widest, nameWidths[i] + (scoreWidths[i] > 0 ? separatorWidth + scoreWidths[i] : 0));
        }
        content = widest;
        lines = nameWidths.length;
        width = content + 2 * INSET;
        height = lines * LINE + LINE + 1;
    }

    /** Where vanilla puts the sidebar: at the right edge, a little below the middle. Resized, it stays there. */
    public int homeX(int screenWidth) {
        return screenWidth - HudLayout.scaled(HudWidget.SIDEBAR, width) - EDGE;
    }

    public int homeY(int screenHeight) {
        return screenHeight / 2 + HudLayout.scaled(HudWidget.SIDEBAR, lines * LINE / 3) - HudLayout.scaled(HudWidget.SIDEBAR, height);
    }

    /** The bottom of the title row's own, darker background. */
    public int titleBottom(int y) {
        return y + LINE;
    }

    public int titleX(int x, int titleWidth) {
        return x + INSET + content / 2 - titleWidth / 2;
    }

    public int titleY(int y) {
        return y + 1;
    }

    /** The top of line {@code index}, counted from the top. */
    public int lineY(int y, int index) {
        return y + LINE + 1 + index * LINE;
    }

    public int nameX(int x, int nameWidth, boolean mirrored) {
        return mirrored ? x + width - INSET - nameWidth : x + INSET;
    }

    public int scoreX(int x, int scoreWidth, boolean mirrored) {
        return mirrored ? x + 1 : x + width - scoreWidth;
    }
}
