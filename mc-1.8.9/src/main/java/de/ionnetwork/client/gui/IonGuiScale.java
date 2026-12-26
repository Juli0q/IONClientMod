package de.ionnetwork.client.gui;

/**
 * The steps of the GUI Scale button. Vanilla 1.8.9 only knows Auto (0), Small, Normal and Large (1 to 3);
 * here the button goes on to 4x, 5x and so on, up to the largest scale the window has room for.
 */
public final class IonGuiScale {
    /** Vanilla's last named step. */
    public static final int LARGE = 3;

    private static final int MIN_WIDTH = 320;
    private static final int MIN_HEIGHT = 240;

    private IonGuiScale() {
    }

    /** The scale a setting stands for on a desktop scaled by {@code desktopScale}; Auto stays Auto. */
    public static int onDesktop(int setting, double desktopScale) {
        return setting == 0 ? 0 : Math.max(setting, (int) Math.round(setting * desktopScale));
    }

    /** The largest scale that leaves the game its 320x240, which is also what Auto picks. */
    public static int largest(int width, int height) {
        return Math.max(1, Math.min(width / MIN_WIDTH, height / MIN_HEIGHT));
    }

    /** The last setting worth offering: the first one that reaches the largest scale. */
    public static int lastSetting(int width, int height, double desktopScale) {
        int largest = largest(width, height);
        int setting = 1;
        while (onDesktop(setting, desktopScale) < largest) setting++;
        return setting;
    }

    /** The setting {@code steps} clicks further on. One that no longer fits the window counts as the last. */
    public static int step(int setting, int steps, int lastSetting) {
        return Math.floorMod(Math.max(0, Math.min(setting, lastSetting)) + steps, lastSetting + 1);
    }
}
