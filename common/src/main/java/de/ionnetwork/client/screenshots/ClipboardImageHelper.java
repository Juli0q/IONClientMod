package de.ionnetwork.client.screenshots;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * A picture on the AWT clipboard, and the small program that puts it there.
 *
 * <p>Minecraft 1.13 and later run AWT headless, where there is no clipboard, so
 * {@link ScreenshotClipboard} starts this class in a JVM of its own ({@link #main}). It is written
 * out of the mod jar as a single class file for that, so it must stay free of nested classes,
 * lambdas that need other classes, and anything else from the mod.
 *
 * <p>The helper prints {@code OK} once the picture is on the clipboard, or {@code ERR} and the
 * reason. Windows and macOS keep the data themselves, so there it ends right away. Under X11 the
 * clipboard is whatever its owner answers with, so the helper stays until something else is
 * copied or the game is gone (its standard input, a pipe from the game, closes).
 */
public final class ClipboardImageHelper implements Transferable, ClipboardOwner {

    private final BufferedImage image;
    private final boolean exitWhenReplaced;

    private ClipboardImageHelper(BufferedImage image, boolean exitWhenReplaced) {
        this.image = image;
        this.exitWhenReplaced = exitWhenReplaced;
    }

    /** Puts the picture in {@code file} on the system clipboard of this JVM. */
    public static void copy(File file) throws IOException {
        ClipboardImageHelper content = new ClipboardImageHelper(load(file), false);
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(content, content);
    }

    public static void main(String[] args) {
        try {
            ClipboardImageHelper content = new ClipboardImageHelper(load(new File(args[0])), true);
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(content, content);
            System.out.println("OK");
            System.out.flush();
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            if (os.contains("win") || os.contains("mac")) {
                Thread.sleep(300);
                end(0);
            }
            while (System.in.read() >= 0) {
                // Nothing is ever written; the read ends when the game does.
            }
            end(0);
        } catch (Throwable t) {
            System.out.println("ERR " + t);
            System.out.flush();
            end(1);
        }
    }

    /**
     * Ends the helper's JVM. Looked up by name because Forge 1.8.9 rewrites every plain
     * {@code System.exit} in a mod's classes to end the game through FML, and logs a warning for
     * each one it finds, although inside the game this is never called.
     */
    private static void end(int status) {
        try {
            Runtime.class.getMethod("exit", int.class).invoke(Runtime.getRuntime(), status);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Without an alpha channel: several programs paste a picture that has one as black. */
    private static BufferedImage load(File file) throws IOException {
        BufferedImage source = ImageIO.read(file);
        if (source == null) {
            throw new IOException(file.getName() + " is not a picture");
        }
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        BufferedImage opaque = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = opaque.createGraphics();
        g.drawImage(source, 0, 0, null);
        g.dispose();
        return opaque;
    }

    @Override
    public DataFlavor[] getTransferDataFlavors() {
        return new DataFlavor[]{DataFlavor.imageFlavor};
    }

    @Override
    public boolean isDataFlavorSupported(DataFlavor flavor) {
        return DataFlavor.imageFlavor.equals(flavor);
    }

    @Override
    public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
        if (!DataFlavor.imageFlavor.equals(flavor)) {
            throw new UnsupportedFlavorException(flavor);
        }
        return image;
    }

    @Override
    public void lostOwnership(Clipboard clipboard, Transferable contents) {
        if (exitWhenReplaced) {
            end(0);
        }
    }
}
