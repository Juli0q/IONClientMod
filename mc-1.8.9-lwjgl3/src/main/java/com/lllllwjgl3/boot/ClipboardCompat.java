package com.lllllwjgl3.boot;

import org.lwjgl.glfw.GLFW;
import org.lwjglx.opengl.Display;

/**
 * The system clipboard through GLFW.
 *
 * <p>Minecraft 1.8.9 reads and writes the clipboard with AWT. Under Wayland that goes through a
 * separate X11 connection of the JVM, which owns no focused window, so the compositor neither
 * hands it what other programs copied nor takes what the game copies. GLFW talks to the clipboard
 * as the game window itself, which works on Wayland and X11 alike. Both calls have to come from
 * the main thread, which is where the game's screens run.
 */
public final class ClipboardCompat {
    private ClipboardCompat() { }

    /** The clipboard text, or null when it cannot be read this way (no window yet, no text in it). */
    public static String get() {
        long window = Display.getHandle();
        if (window <= 0) return null;
        try {
            String text = GLFW.glfwGetClipboardString(window);
            return text == null ? "" : text;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Puts text on the clipboard; false when that did not work and the caller should use AWT. */
    public static boolean set(String text) {
        long window = Display.getHandle();
        if (window <= 0 || text == null) return false;
        try {
            GLFW.glfwSetClipboardString(window, text);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Gets ready for {@link #setImage}: a compositor wants to know which click or key asked for it. */
    public static void prepareImage() {
        if (Display.getHandle() > 0) WaylandImageClipboard.prepare();
    }

    /** Puts a PNG on the clipboard as a picture. Only a Wayland window can; false otherwise or on failure. */
    public static boolean setImage(byte[] png) {
        if (Display.getHandle() <= 0 || png == null) return false;
        try {
            return WaylandImageClipboard.set(png);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
