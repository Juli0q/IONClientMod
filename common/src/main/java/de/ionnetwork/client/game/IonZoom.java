package de.ionnetwork.client.game;

import de.ionnetwork.client.IonSettings;

/**
 * The zoom key: while it is held the field of view is divided by the zoom level, and the mouse
 * turns the view that much slower, so aiming feels the same as unzoomed. The wheel zooms further
 * in or back out until the key is let go; the next press starts at the level from the settings.
 */
public final class IonZoom {

    private static final double MIN = 1.5;
    private static final double MAX = 40.0;
    /** One notch of the wheel. */
    private static final double STEP = 1.2;

    private static volatile boolean held;
    private static volatile double level = 1.0;

    private IonZoom() {
    }

    /** Tells the zoom whether its key is down right now. */
    public static void hold(boolean down) {
        if (down && !held) {
            level = IonSettings.zoomLevel();
        }
        held = down;
    }

    public static boolean active() {
        return held;
    }

    /** A turn of the wheel while zooming; answers whether the zoom took it (so the hotbar does not). */
    public static boolean scroll(double amount) {
        if (!held || amount == 0 || !IonSettings.zoomScroll()) {
            return false;
        }
        double next = amount > 0 ? level * STEP : level / STEP;
        level = Math.max(MIN, Math.min(MAX, next));
        return true;
    }

    /** The world's field of view, in degrees. */
    public static double fov(double fov) {
        return held ? fov / level : fov;
    }

    /**
     * The mouse sensitivity setting to turn with while zooming. Minecraft turns the view by
     * {@code (0.6 s + 0.2)^3}, so the answer is the {@code s} that makes that cube smaller by the
     * zoom level; it may be below zero, which the formula takes without trouble.
     */
    public static double sensitivity(double setting) {
        if (!held) {
            return setting;
        }
        double base = setting * 0.6 + 0.2;
        return (base / Math.cbrt(level) - 0.2) / 0.6;
    }
}
