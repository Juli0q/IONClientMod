package com.lllllwjgl3.boot;

import org.lwjgl.glfw.GLFW;
import org.lwjglx.opengl.Display;
import org.lwjglx.opengl.DisplayMode;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;

/**
 * Copies a file as image/png from a Wayland window, reads it back with {@code wl-paste} and compares,
 * twice, with {@code wl-copy} taking the clipboard after each. Run by hand with a PNG as argument and
 * a program that presses a key or clicks in the window; without the program there is only one round,
 * as a compositor wants new input before the game may take the clipboard back. It
 * needs the focus and replaces the clipboard, so give it a compositor of its own:
 * {@code kwin_wayland --virtual --socket test-0 --exit-with-session <script that starts this>}.
 *
 * <p>Copying text with GLFW is left out on purpose: without a real key press GLFW has only an old
 * input serial, and KWin turns a clipboard change with one down.
 */
public final class WaylandImageClipboardSmoke {
    public static void main(String[] args) throws Exception {
        GLFW.glfwInitHint(GLFW.GLFW_PLATFORM, GLFW.GLFW_PLATFORM_WAYLAND);
        byte[] png = Files.readAllBytes(new File(args[0]).toPath());
        Display.setDisplayMode(new DisplayMode(320, 240));
        Display.setTitle("Image clipboard");
        Display.class.getMethod("create").invoke(null);
        try {
            run(60);
            ClipboardCompat.prepareImage();
            for (int i = 0; i < 2; i++) {
                if (!ClipboardCompat.setImage(png)) throw new AssertionError("setImage failed in round " + i);
                byte[] pasted = paste("image/png");
                if (!Arrays.equals(png, pasted)) throw new AssertionError("pasted " + pasted.length + " of " + png.length);
                // Another program takes the clipboard over; the next round has to win it back.
                Process other = new ProcessBuilder("wl-copy", "other " + i)
                        .redirectErrorStream(true).redirectOutput(new File("/dev/null")).start();
                for (int j = 0; j < 500 && other.isAlive(); j++) run(1);
                String text = new String(paste("text/plain"), "UTF-8");
                if (!text.equals("other " + i)) throw new AssertionError("text was '" + text + "'");
                if (args.length < 2) break;
                Process input = new ProcessBuilder(args[1]).inheritIO().start();
                for (int j = 0; j < 500 && input.isAlive(); j++) run(1);
                run(20);
            }
            System.out.println("IMAGE_CLIPBOARD_OK " + png.length + " bytes");
        } finally {
            Display.destroy();
        }
    }

    private static void run(int frames) throws Exception {
        for (int i = 0; i < frames; i++) {
            Display.update();
            Thread.sleep(10);
        }
    }

    private static byte[] paste(String type) throws Exception {
        File out = File.createTempFile("paste", null);
        try {
            Process process = new ProcessBuilder("wl-paste", "--no-newline", "--type", type)
                    .redirectOutput(out).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            for (int i = 0; i < 500 && process.isAlive(); i++) run(1);
            if (process.isAlive()) {
                process.destroy();
                throw new AssertionError("paste hangs");
            }
            return Files.readAllBytes(out.toPath());
        } finally {
            out.delete();
        }
    }
}
