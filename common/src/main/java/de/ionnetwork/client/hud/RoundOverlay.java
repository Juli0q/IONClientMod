package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonGameInfo;
import de.ionnetwork.client.game.IonGameModes;

import java.util.Locale;

/**
 * What a round draws at fixed places of the HUD, unlike the {@link HudWidget}s: the hit marker and
 * the damage arc around the crosshair, and the kit items on the experience bar.
 *
 * <p>Pure Java 8, no Minecraft imports: each version hands in a {@link Painter} and calls this right
 * after the game drew the part in question.
 */
public final class RoundOverlay {

    /** The game's drawing, in GUI pixels; colours are ARGB and blended. */
    public interface Painter {
        void fill(int left, int top, int right, int bottom, int color);

        void text(String text, int x, int y, int color, boolean shadow);

        int textWidth(String text);
    }

    private static final long HIT_MILLIS = 1000;
    private static final int HIT_COLOR = 0xFFFFFF;
    private static final int KIT_HIT_COLOR = 0xFFAA00;
    /** How far from the crosshair's middle the marker's four strokes begin, and how long they are. */
    private static final int HIT_GAP = 3;
    private static final int HIT_STROKE = 4;

    private static final long DAMAGE_MILLIS = 800;
    private static final int DAMAGE_COLOR = 0xFF3333;
    private static final int DAMAGE_ALPHA = 0xC8;
    /** Half of the arc, in degrees. */
    private static final double DAMAGE_HALF_ARC = 14;
    private static final int DAMAGE_THICKNESS = 3;
    /** The arc's distance from the top and bottom edge. */
    private static final int DAMAGE_EDGE = 30;

    /** The game's experience bar: 182 by 5, its top 29 above the bottom edge. */
    private static final int BAR_WIDTH = 182;
    private static final int BAR_TOP = 29;
    private static final int BAR_HEIGHT = 5;
    private static final long SHINE_MILLIS = 2000;
    private static final int SHINE_HALF_WIDTH = 12;
    private static final int SHINE_ALPHA = 0x50;
    private static final long PULSE_MILLIS = 1500;
    private static final int PULSE_ALPHA = 0x40;

    private static final int LEVEL_BOTTOM = 35;
    private static final int LEVEL_COLOR = 0xFF80FF20;
    private static final int LEVEL_OUTLINE = 0xFF000000;

    private RoundOverlay() {
    }

    /** The hit marker and the damage arc. */
    public static void drawCrosshair(Painter painter, int width, int height, float playerYaw, long now) {
        IonGameInfo.Damage damage = IonGameInfo.damage();
        if (damage != null && IonGameModes.damageDirection() && running(damage.at, DAMAGE_MILLIS, now)) {
            damageArc(painter, width, height, Math.toRadians(damage.yaw - playerYaw), fade(DAMAGE_ALPHA, damage.at, DAMAGE_MILLIS, now));
        }
        IonGameInfo.Hit hit = IonGameInfo.hit();
        if (hit != null && IonGameModes.hitMarker() && running(hit.at, HIT_MILLIS, now)) {
            hitMarker(painter, width / 2, height / 2, hit, fade(0xFF, hit.at, HIT_MILLIS, now));
        }
    }

    private static boolean running(long since, long millis, long now) {
        return now - since < millis;
    }

    private static int fade(int alpha, long since, long millis, long now) {
        return (int) (alpha * (1 - Math.max(0, now - since) / (double) millis));
    }

    private static void hitMarker(Painter painter, int x, int y, IonGameInfo.Hit hit, int alpha) {
        int color = alpha << 24 | (hit.kitItem ? KIT_HIT_COLOR : HIT_COLOR);
        int end = HIT_GAP + HIT_STROKE + (hit.kitItem ? 1 : 0);
        for (int out = HIT_GAP; out < end; out++) {
            painter.fill(x + out, y + out, x + out + 1, y + out + 1, color);
            painter.fill(x - out - 1, y + out, x - out, y + out + 1, color);
            painter.fill(x + out, y - out - 1, x + out + 1, y - out, color);
            painter.fill(x - out - 1, y - out - 1, x - out, y - out, color);
        }
        // The game's font takes an alpha below 4 for "none given" and would draw the text solid.
        if (alpha >= 4) {
            String distance = metres(hit.distance);
            painter.text(distance, x - painter.textWidth(distance) / 2, y + 14, color, true);
        }
    }

    /** "12.5m" */
    static String metres(double blocks) {
        return String.format(Locale.ROOT, "%.1fm", blocks);
    }

    /**
     * A piece of a circle around the crosshair, drawn row by row in one go, so that no pixel is
     * blended twice.
     *
     * @param angle where it points: 0 is up, that is ahead, and a quarter turn is to the right
     */
    private static void damageArc(Painter painter, int width, int height, double angle, int alpha) {
        int color = alpha << 24 | DAMAGE_COLOR;
        int outer = Math.max(DAMAGE_THICKNESS + 1, Math.min(width, height) / 2 - DAMAGE_EDGE);
        int inner = outer - DAMAGE_THICKNESS;
        double towardsX = Math.sin(angle);
        double towardsY = -Math.cos(angle);
        double least = Math.cos(Math.toRadians(DAMAGE_HALF_ARC));
        for (int row = -outer; row < outer; row++) {
            int start = Integer.MIN_VALUE;
            for (int column = -outer; column <= outer; column++) {
                double x = column + 0.5;
                double y = row + 0.5;
                double squared = x * x + y * y;
                boolean in = column < outer && squared >= inner * inner && squared < outer * outer
                        && x * towardsX + y * towardsY >= least * Math.sqrt(squared);
                if (in && start == Integer.MIN_VALUE) {
                    start = column;
                } else if (!in && start != Integer.MIN_VALUE) {
                    painter.fill(width / 2 + start, height / 2 + row, width / 2 + column, height / 2 + row + 1, color);
                    start = Integer.MIN_VALUE;
                }
            }
        }
    }

    /**
     * Over the experience bar: a shine that runs along it while no more kit items fit, a slow red
     * pulse once none are charged any more.
     */
    public static void drawExperience(Painter painter, int width, int height, long now) {
        IonGameInfo.Kit kit = kit();
        if (kit == null || !kit.full() && !kit.chargeEnded) {
            return;
        }
        int left = width / 2 - BAR_WIDTH / 2;
        int top = height - BAR_TOP;
        if (!kit.full()) {
            double wave = (Math.sin(now % PULSE_MILLIS / (double) PULSE_MILLIS * 2 * Math.PI) + 1) / 2;
            int alpha = (int) (wave * PULSE_ALPHA);
            if (alpha > 0) {
                painter.fill(left, top, left + BAR_WIDTH, top + BAR_HEIGHT, alpha << 24 | DAMAGE_COLOR);
            }
            return;
        }
        double run = now % SHINE_MILLIS / (double) SHINE_MILLIS;
        int middle = (int) (run * (BAR_WIDTH + 2 * SHINE_HALF_WIDTH)) - SHINE_HALF_WIDTH;
        for (int column = Math.max(0, middle - SHINE_HALF_WIDTH); column < Math.min(BAR_WIDTH, middle + SHINE_HALF_WIDTH); column++) {
            double away = (column - middle) / (double) SHINE_HALF_WIDTH;
            int alpha = (int) ((1 - away * away) * SHINE_ALPHA);
            if (alpha > 0) {
                painter.fill(left + column, top, left + column + 1, top + BAR_HEIGHT, alpha << 24 | 0xFFFFFF);
            }
        }
    }

    /** What stands in the experience level's place ("3/8"), or null to leave the level to the game. */
    public static String level() {
        IonGameInfo.Kit kit = kit();
        return kit == null ? null : kit.items + "/" + kit.most;
    }

    /** Draws {@link #level()} as the game draws the level. */
    public static void drawLevel(Painter painter, int width, int height) {
        String level = level();
        if (level == null) {
            return;
        }
        int x = (width - painter.textWidth(level)) / 2;
        int y = height - LEVEL_BOTTOM;
        painter.text(level, x + 1, y, LEVEL_OUTLINE, false);
        painter.text(level, x - 1, y, LEVEL_OUTLINE, false);
        painter.text(level, x, y + 1, LEVEL_OUTLINE, false);
        painter.text(level, x, y - 1, LEVEL_OUTLINE, false);
        painter.text(level, x, y, LEVEL_COLOR, false);
    }

    private static IonGameInfo.Kit kit() {
        return IonGameModes.kitBar() ? IonGameInfo.kit() : null;
    }

    /** Whether the hearts are drawn as hardcore's. */
    public static boolean flawlessHearts() {
        return IonGameModes.flawlessHearts() && IonGameInfo.flawless();
    }
}
