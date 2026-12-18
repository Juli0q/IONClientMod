package de.ionnetwork.client.compat;

import java.io.File;
import java.util.Locale;

/**
 * Opens links, files and folders with {@code xdg-open} on Linux.
 *
 * <p>Minecraft 1.8.9 opens them through {@code java.awt.Desktop}, which on Linux only works when
 * the JVM finds the GNOME libraries it was built against. On other desktops, and inside the
 * sandbox of a Flatpak launcher, it reports that it is not supported and the click does nothing.
 * {@code xdg-open} is what every Linux desktop provides for this, sandboxed or not.
 */
public final class LinkOpener {

    private static final boolean LINUX = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");

    private LinkOpener() {
    }

    /** Starts xdg-open for a URL or path; false when this is not Linux or it could not be started. */
    public static boolean open(String target) {
        if (!LINUX || target == null || target.isEmpty()) {
            return false;
        }
        try {
            ProcessBuilder builder = new ProcessBuilder("xdg-open", target);
            // Nobody reads what it prints; a full pipe would leave it hanging.
            File sink = new File("/dev/null");
            builder.redirectErrorStream(true);
            builder.redirectOutput(sink);
            builder.start();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
