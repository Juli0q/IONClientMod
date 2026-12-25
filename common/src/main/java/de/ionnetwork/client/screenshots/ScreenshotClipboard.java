package de.ionnetwork.client.screenshots;

import java.awt.GraphicsEnvironment;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Puts a screenshot on the system clipboard as a picture, so it can be pasted into a chat or an
 * image editor.
 *
 * <p>Neither LWJGL nor GLFW copies anything but text, and what else there is depends on where the
 * game runs:
 * <ul>
 * <li><b>AWT</b> is the general way. 1.8.9 uses it directly; 1.13 and later run AWT headless
 * (no clipboard), so there {@link ClipboardImageHelper} is started in a JVM of its own.</li>
 * <li><b>Linux</b> first tries the desktop's own tools, {@code wl-copy} on Wayland and
 * {@code xclip} on X11, because AWT speaks X11 only and compositors differ in what they take from
 * X11 programs. KWin takes the clipboard from one only while an X11 window has the focus, so
 * from a Wayland-native game window (the LWJGL3 runtime on 1.8.9) AWT would report success and
 * change nothing; that combination is refused with a message instead. Inside a Flatpak the
 * host's {@code wl-copy} is tried through {@code flatpak-spawn}, which works when the launcher
 * was given that permission. Where none of these exist, a Wayland window that can do so puts the
 * picture there itself ({@link WindowClipboard}); it is not the first choice because the picture
 * then leaves the clipboard with the game.</li>
 * </ul>
 *
 * <p>{@code -Dionclient.screenshots.clipboard=wl-copy|xclip|window|awt|helper} forces one way, for testing.
 */
public final class ScreenshotClipboard {

    private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    private static final boolean LINUX = OS.contains("linux");
    private static final boolean WINDOWS = OS.contains("win");
    private static final String HELPER_CLASS = ClipboardImageHelper.class.getName();
    private static final long TOOL_TIMEOUT_MS = 5_000;
    private static final long HELPER_TIMEOUT_MS = 15_000;

    private static File helperDir;
    /** The helper holding the X11 clipboard at the moment, if any. */
    private static Process helper;

    private ScreenshotClipboard() {
    }

    /** The game window's own way to the clipboard, where a version has one. */
    public interface WindowClipboard {
        /** Offers the PNG to other programs; false when that did not work. Not called on the game thread. */
        boolean copy(byte[] png) throws Exception;
    }

    /** {@link #copy(File, boolean, WindowClipboard)} for a window that cannot copy pictures. */
    public static String copy(File png, boolean waylandWindow) {
        return copy(png, waylandWindow, null);
    }

    /**
     * Copies the picture in {@code png}. Takes up to a few seconds (a tool or a JVM is started),
     * so not for the game thread.
     *
     * @param waylandWindow whether the game window is a Wayland-native one (not X11 or XWayland)
     * @param window how the window copies a picture, or null
     * @return null when the picture is on the clipboard, otherwise why it is not
     */
    public static synchronized String copy(File png, boolean waylandWindow, WindowClipboard window) {
        try {
            if (!png.isFile()) {
                return "the file is gone";
            }
            String forced = System.getProperty("ionclient.screenshots.clipboard", "");
            switch (forced) {
                case "wl-copy":
                    return wlCopy(png, false) ? null : "wl-copy did not work";
                case "xclip":
                    return xclip(png) ? null : "xclip did not work";
                case "window":
                    return throughWindow(png, window) ? null : "the game window could not copy it";
                case "awt":
                    ClipboardImageHelper.copy(png);
                    return null;
                case "helper":
                    return helper(png);
                default:
                    return LINUX ? copyOnLinux(png, waylandWindow, window) : awt(png);
            }
        } catch (Throwable t) {
            String message = t.getMessage();
            return message == null || message.isEmpty() ? t.getClass().getSimpleName() : message;
        }
    }

    private static String copyOnLinux(File png, boolean waylandWindow, WindowClipboard window) throws IOException {
        boolean wayland = waylandWindow || !env("WAYLAND_DISPLAY").isEmpty();
        boolean x11 = !env("DISPLAY").isEmpty();
        if (wayland && wlCopy(png, false)) {
            return null;
        }
        if (x11 && !waylandWindow && xclip(png)) {
            return null;
        }
        if (wayland && new File("/.flatpak-info").exists() && wlCopy(png, true)) {
            return null;
        }
        if (waylandWindow && throughWindow(png, window)) {
            return null;
        }
        boolean kde = env("XDG_CURRENT_DESKTOP").toUpperCase(Locale.ROOT).contains("KDE") || !env("KDE_FULL_SESSION").isEmpty();
        if (x11 && !(waylandWindow && kde)) {
            return awt(png);
        }
        return wayland ? "wl-clipboard (wl-copy) is needed for this" : "no clipboard found";
    }

    private static String awt(File png) throws IOException {
        if (GraphicsEnvironment.isHeadless()) {
            return helper(png);
        }
        ClipboardImageHelper.copy(png);
        return null;
    }

    private static boolean throughWindow(File png, WindowClipboard window) {
        if (window == null) {
            return false;
        }
        try {
            return window.copy(Files.readAllBytes(png.toPath()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean wlCopy(File png, boolean onHost) {
        List<String> command = new ArrayList<>();
        if (onHost) {
            command.addAll(Arrays.asList("flatpak-spawn", "--host"));
        }
        command.addAll(Arrays.asList("wl-copy", "--type", "image/png"));
        return run(command, png);
    }

    private static boolean xclip(File png) {
        return run(Arrays.asList("xclip", "-selection", "clipboard", "-t", "image/png", "-i", png.getAbsolutePath()), null);
    }

    /**
     * Runs a tool to its end and says whether it reported success; a tool that is not installed
     * is just a false. Both tools put a copy of themselves in the background to keep serving the
     * clipboard, which is why nothing of their output may be a pipe: it would never close.
     */
    private static boolean run(List<String> command, File input) {
        try {
            ProcessBuilder builder = new ProcessBuilder(command);
            File sink = new File("/dev/null");
            builder.redirectErrorStream(true);
            builder.redirectOutput(sink);
            builder.redirectInput(input != null ? input : sink);
            Process process = builder.start();
            if (!process.waitFor(TOOL_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                process.destroy();
                return false;
            }
            return process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Starts {@link ClipboardImageHelper} with the JVM the game runs on and waits for its answer. */
    private static String helper(File png) throws IOException {
        if (helper != null) {
            helper.destroy();
            helper = null;
        }
        File java = new File(new File(System.getProperty("java.home"), "bin"), WINDOWS ? "javaw.exe" : "java");
        if (!java.isFile()) {
            java = new File(java.getParentFile(), WINDOWS ? "java.exe" : "java");
        }
        ProcessBuilder builder = new ProcessBuilder(java.getAbsolutePath(), "-Djava.awt.headless=false",
                "-Dapple.awt.UIElement=true", "-Xmx768m", "-cp", helperDir().getAbsolutePath(), HELPER_CLASS, png.getAbsolutePath());
        // Whatever the game's JVM was told through the environment (agents, heap sizes) is not for the helper.
        builder.environment().remove("JAVA_TOOL_OPTIONS");
        builder.environment().remove("_JAVA_OPTIONS");
        builder.redirectError(new File(WINDOWS ? "NUL" : "/dev/null"));
        Process process = builder.start();

        String[] answer = new String[1];
        Thread reader = new Thread(() -> {
            try {
                // Not closed: the helper may live on, and its pipes with it.
                answer[0] = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8)).readLine();
            } catch (IOException e) {
                // Left null: reported as no answer.
            }
        }, "ION Client clipboard helper");
        reader.setDaemon(true);
        reader.start();
        try {
            reader.join(HELPER_TIMEOUT_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        String line = answer[0];
        if ("OK".equals(line)) {
            // On Linux it stays to answer for the clipboard; its input pipe closing with the game ends it.
            helper = process;
            return null;
        }
        process.destroy();
        return line != null && line.startsWith("ERR ") ? line.substring(4) : "the clipboard helper did not answer";
    }

    /** The helper's class file, copied out of the mod jar once per session so a plain JVM can run it. */
    private static File helperDir() throws IOException {
        if (helperDir != null) {
            return helperDir;
        }
        String resource = HELPER_CLASS.replace('.', '/') + ".class";
        File dir = Files.createTempDirectory("ionclient-clipboard").toFile();
        File target = new File(dir, resource);
        File parent = target.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("cannot create " + parent);
        }
        try (InputStream in = ScreenshotClipboard.class.getResourceAsStream("/" + resource)) {
            if (in == null) {
                throw new IOException("the clipboard helper is missing from the mod");
            }
            Files.copy(in, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        // Deleted at exit in the reverse order of asking: the folders are asked first, outermost first.
        List<File> created = new ArrayList<>();
        for (File file = target; file != null && !file.equals(dir.getParentFile()); file = file.getParentFile()) {
            created.add(0, file);
        }
        for (File file : created) {
            file.deleteOnExit();
        }
        helperDir = dir;
        return dir;
    }

    private static String env(String name) {
        String value = System.getenv(name);
        return value == null ? "" : value.trim();
    }
}
