package de.ionnetwork.client.laby;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Starts ION Launcher through its {@code ionlauncher://} links, which the launcher registers with
 * the system. LabyMod's own link opening goes through {@link java.net.URL}, which refuses any
 * scheme Java has no handler for, so this asks the system itself.
 */
final class LauncherLink {

  /** Opens the launcher and has it update the addon (IONLauncher, docs/deep-links.md). */
  static final String UPDATE_ADDON = "ionlauncher://labymod/update";

  private static final String OS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

  private LauncherLink() {
  }

  /**
   * Opens a launcher link. Waits for the system's answer, so not for the render thread.
   *
   * @return false when no launcher is registered for the links
   */
  static boolean open(String link) throws IOException, InterruptedException {
    if (OS.contains("win")) {
      // Windows would answer an unknown scheme with a dialog about the Microsoft Store.
      return run("reg", "query", "HKCR\\ionlauncher") && run("rundll32", "url.dll,FileProtocolHandler", link);
    }
    if (OS.contains("mac")) {
      return run("open", link);
    }
    return !handlerMissing(link) && run("xdg-open", link);
  }

  /**
   * Whether a Linux desktop says nothing handles the link's scheme. Asked first because xdg-open
   * reports success for unknown schemes on some desktops. Inside Laby Launcher's Flatpak it can't
   * be asked, and the desktop's own dialog has to do.
   */
  private static boolean handlerMissing(String link) throws InterruptedException {
    if (new File("/.flatpak-info").exists()) {
      return false;
    }
    try {
      Process process = new ProcessBuilder("xdg-mime", "query", "default",
          "x-scheme-handler/" + link.substring(0, link.indexOf(':')))
          .redirectError(new File("/dev/null"))
          .start();
      String handler = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
      return process.waitFor() == 0 && handler.trim().isEmpty();
    } catch (IOException e) {
      return false;
    }
  }

  private static boolean run(String... command) throws IOException, InterruptedException {
    // Nobody reads what it prints; a full pipe would leave it hanging.
    Process process = new ProcessBuilder(command)
        .redirectErrorStream(true)
        .redirectOutput(new File(OS.contains("win") ? "NUL" : "/dev/null"))
        .start();
    // On some desktops xdg-open runs as long as the program it started: still running is a yes.
    return !process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() == 0;
  }
}
