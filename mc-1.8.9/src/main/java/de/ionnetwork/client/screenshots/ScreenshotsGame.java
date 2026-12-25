package de.ionnetwork.client.screenshots;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.compat.ClipboardBridge;
import de.ionnetwork.client.compat.LinkOpener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.util.ResourceLocation;

import java.io.File;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** What the screenshot screens need from the game on 1.8.9. */
public final class ScreenshotsGame {

    private ScreenshotsGame() {
    }

    public static File folder() {
        return new File(Minecraft.getMinecraft().mcDataDir, "screenshots");
    }

    /** Whether {@code file} is a picture in the game's screenshots folder (the one chat's "Saved screenshot" link names). */
    public static boolean isScreenshot(File file) {
        if (!file.isFile() || !file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
            return false;
        }
        try {
            return folder().getCanonicalFile().equals(file.getCanonicalFile().getParentFile());
        } catch (IOException e) {
            return false;
        }
    }

    /** Opens a file or folder with the desktop's program for it: xdg-open on Linux (see {@link LinkOpener}), else AWT like vanilla. */
    public static void open(File target) {
        try {
            if (!LinkOpener.open(target.getAbsolutePath())) {
                java.awt.Desktop.getDesktop().open(target);
            }
        } catch (Throwable t) {
            IonClient.LOGGER.error("Could not open {}", target, t);
        }
    }

    /**
     * Whether the game window is a Wayland-native one, which only the LWJGL3 runtime makes. AWT
     * cannot reach every Wayland compositor's clipboard from there (see {@link ScreenshotClipboard}).
     */
    public static boolean waylandWindow() {
        return "wayland".equals(System.getProperty("lllllwjgl3.detectedBackend"));
    }

    /** Puts a PNG on the clipboard through the game window, from any thread but the game's. */
    public static boolean copyThroughWindow(byte[] png) throws Exception {
        return Minecraft.getMinecraft().addScheduledTask(() -> ClipboardBridge.setImage(png)).get(5, TimeUnit.SECONDS);
    }

    public static void playClick() {
        Minecraft.getMinecraft().getSoundHandler().playSound(PositionedSoundRecord.create(new ResourceLocation("gui.button.press"), 1.0F));
    }
}
