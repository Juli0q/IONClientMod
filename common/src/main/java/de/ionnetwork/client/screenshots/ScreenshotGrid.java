package de.ionnetwork.client.screenshots;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Where the screenshot list puts things, shared by every version's screen: a heading per day
 * ("Today", "Yesterday", a date) over rows of 16:9 thumbnails that fill the width. Positions are
 * relative to the top-left corner of the list's contents; the screen scrolls and clips them.
 */
public final class ScreenshotGrid {

    /** Space between thumbnails. */
    public static final int GAP = 4;
    /** A day heading's line, including the gap to its thumbnails. */
    public static final int HEADING_HEIGHT = 13;
    /** Space between one day's last row and the next day's heading. */
    public static final int DAY_GAP = 6;
    /** How wide a thumbnail wants to be; the columns stretch a little to fill the row. */
    public static final int TILE_WIDTH = 112;
    /** Room kept on both sides of the list, and for its scrollbar on the right. */
    public static final int MARGIN = 20;
    public static final int SCROLLBAR_WIDTH = 6;

    /** Where a thumbnail goes. */
    public static final class Tile {
        /** Index into the list of shots the grid was laid out for. */
        public final int index;
        public final int x;
        public final int y;

        Tile(int index, int x, int y) {
            this.index = index;
            this.x = x;
            this.y = y;
        }
    }

    /** Where a day heading goes. */
    public static final class Heading {
        public final String text;
        public final int y;

        Heading(String text, int y) {
            this.text = text;
            this.y = y;
        }
    }

    public final int columns;
    public final int tileWidth;
    public final int tileHeight;
    /** The width the tiles take up; the screen centres this. */
    public final int width;
    /** The height of everything, for scrolling. */
    public final int height;
    public final List<Heading> headings;
    public final List<Tile> tiles;

    private ScreenshotGrid(int columns, int tileWidth, int tileHeight, int height, List<Heading> headings, List<Tile> tiles) {
        this.columns = columns;
        this.tileWidth = tileWidth;
        this.tileHeight = tileHeight;
        this.width = columns * tileWidth + (columns - 1) * GAP;
        this.height = height;
        this.headings = Collections.unmodifiableList(headings);
        this.tiles = Collections.unmodifiableList(tiles);
    }

    /**
     * Lays {@code shots} (newest first) out in a list {@code available} pixels wide.
     *
     * @param now the current time, which decides what "Today" is
     */
    public static ScreenshotGrid layout(List<Screenshots.Shot> shots, int available, long now) {
        int columns = Math.max(2, (available + GAP) / (TILE_WIDTH + GAP));
        int tileWidth = Math.max(16, (available - (columns - 1) * GAP) / columns);
        int tileHeight = tileWidth * 9 / 16;

        List<Heading> headings = new ArrayList<>();
        List<Tile> tiles = new ArrayList<>();
        int y = 0;
        int column = 0;
        long day = Long.MIN_VALUE;
        for (int i = 0; i < shots.size(); i++) {
            long taken = shots.get(i).taken;
            if (i == 0 || !Screenshots.sameDay(taken, day)) {
                if (i > 0) {
                    // Finish the previous day's row.
                    y += (column > 0 ? tileHeight + GAP : 0) - GAP + DAY_GAP;
                }
                day = taken;
                column = 0;
                headings.add(new Heading(Screenshots.dayLabel(taken, now), y));
                y += HEADING_HEIGHT;
            }
            tiles.add(new Tile(i, column * (tileWidth + GAP), y));
            if (++column == columns) {
                column = 0;
                y += tileHeight + GAP;
            }
        }
        if (!tiles.isEmpty()) {
            y += (column > 0 ? tileHeight + GAP : 0) - GAP;
        }
        return new ScreenshotGrid(columns, tileWidth, tileHeight, y, headings, tiles);
    }

    /** The shot whose thumbnail covers a point of the contents, or -1. */
    public int tileAt(int x, int y) {
        for (Tile tile : tiles) {
            if (x >= tile.x && x < tile.x + tileWidth && y >= tile.y && y < tile.y + tileHeight) {
                return tile.index;
            }
        }
        return -1;
    }

    /**
     * The scroll offset that brings shot {@code index} into a view {@code viewHeight} tall, starting
     * from {@code scroll}. A shot above the view comes down with room for a heading over it, so the
     * newest one brings "Today" along.
     */
    public int scrollTo(int index, int scroll, int viewHeight) {
        for (Tile tile : tiles) {
            if (tile.index != index) {
                continue;
            }
            if (tile.y < scroll) {
                scroll = tile.y - HEADING_HEIGHT;
            } else if (tile.y + tileHeight > scroll + viewHeight) {
                scroll = tile.y + tileHeight - viewHeight;
            }
            break;
        }
        return clampScroll(scroll, viewHeight);
    }

    public int clampScroll(int scroll, int viewHeight) {
        return Math.max(0, Math.min(scroll, height - viewHeight));
    }

    /**
     * The part of a {@code sourceWidth} x {@code sourceHeight} picture that fills a tile without
     * distorting it (centred, the overhang cut off), as {@code {u, v, width, height}} in picture pixels.
     */
    public int[] crop(int sourceWidth, int sourceHeight) {
        if (sourceWidth <= 0 || sourceHeight <= 0) {
            return new int[]{0, 0, 1, 1};
        }
        // Compare the aspect ratios without dividing: source wider than the tile -> cut the sides.
        if ((long) sourceWidth * tileHeight > (long) sourceHeight * tileWidth) {
            int width = Math.max(1, (int) ((long) sourceHeight * tileWidth / tileHeight));
            return new int[]{(sourceWidth - width) / 2, 0, width, sourceHeight};
        }
        int height = Math.max(1, (int) ((long) sourceWidth * tileHeight / tileWidth));
        return new int[]{0, (sourceHeight - height) / 2, sourceWidth, height};
    }
}
