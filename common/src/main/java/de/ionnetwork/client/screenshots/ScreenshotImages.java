package de.ionnetwork.client.screenshots;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Reads screenshots into pixels a version can upload as a texture: the full picture, or a
 * thumbnail for the list. Thumbnails are kept as small JPEGs in {@code ionclient/screenshot-thumbs}
 * beside the game's folders, so only the first look at a screenshot has to decode the whole PNG.
 *
 * <p>Everything here is slow enough (a 4K PNG takes a few hundred milliseconds) to belong on a
 * worker thread; {@link ScreenshotLoader} runs it there.
 */
public final class ScreenshotImages {

    /** A thumbnail's width in pixels; its height follows the picture's shape. */
    public static final int THUMB_WIDTH = 320;
    /** A thumbnail is never taller than this, however narrow the picture. */
    public static final int THUMB_MAX_HEIGHT = 480;
    private static final float THUMB_QUALITY = 0.85f;

    private ScreenshotImages() {
    }

    /** An opaque picture, row by row from the top, one {@code 0xFFRRGGBB} int per pixel. */
    public static final class Pixels {
        public final int width;
        public final int height;
        public final int[] argb;

        public Pixels(int width, int height, int[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }
    }

    /**
     * Decodes a picture, scaled down (never up) to fit {@code maxWidth} x {@code maxHeight}.
     * A picture several times too big is already thinned out while it is read, which keeps a
     * thumbnail of a 4K screenshot from needing the whole 4K picture in memory.
     */
    public static Pixels read(File file, int maxWidth, int maxHeight) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
            if (in == null) {
                throw new IOException("cannot open " + file);
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new IOException(file.getName() + " is not a picture");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int sourceWidth = reader.getWidth(0);
                int sourceHeight = reader.getHeight(0);
                double scale = Math.min(1.0, Math.min(maxWidth / (double) sourceWidth, maxHeight / (double) sourceHeight));
                int width = Math.max(1, (int) Math.round(sourceWidth * scale));
                int height = Math.max(1, (int) Math.round(sourceHeight * scale));
                // Every step-th pixel while reading, leaving at least twice the target to smooth down from.
                int step = Math.max(1, (int) Math.floor(1.0 / (scale * 2.0)));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return pixels(reader.read(0, param), width, height);
            } finally {
                reader.dispose();
            }
        } catch (RuntimeException e) {
            // A damaged file makes the decoders throw all sorts of things.
            throw new IOException("cannot read " + file.getName(), e);
        }
    }

    /**
     * The thumbnail of {@code shot}: from {@code cacheDir} when it is there, otherwise made from
     * the screenshot and saved there. Without a cache folder (null) it is made each time.
     */
    public static Pixels thumbnail(Screenshots.Shot shot, File cacheDir) throws IOException {
        File cached = cacheDir == null ? null : new File(cacheDir, cacheName(shot));
        if (cached != null && cached.isFile()) {
            try {
                BufferedImage image = ImageIO.read(cached);
                if (image != null) {
                    return pixels(image, image.getWidth(), image.getHeight());
                }
            } catch (IOException | RuntimeException e) {
                // Unreadable (half written, say): made again below.
            }
        }
        Pixels thumb = read(shot.file, THUMB_WIDTH, THUMB_MAX_HEIGHT);
        if (cached != null) {
            try {
                save(thumb, cached);
            } catch (IOException | RuntimeException e) {
                // The cache is a convenience; the thumbnail is still shown.
            }
        }
        return thumb;
    }

    /**
     * The cache file of a screenshot. Its size and date are part of the name, so a screenshot that
     * was replaced by another one of the same name gets a new thumbnail.
     */
    static String cacheName(Screenshots.Shot shot) {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < shot.name.length() && name.length() < 80; i++) {
            char c = shot.name.charAt(i);
            name.append(c < 128 && (Character.isLetterOrDigit(c) || c == '.' || c == '-' || c == '_') ? c : '_');
        }
        return name + "-" + Long.toHexString(shot.size) + "-" + Long.toHexString(shot.modified) + ".jpg";
    }

    /** Deletes the cached thumbnails of screenshots that are gone. */
    public static void prune(File cacheDir, List<Screenshots.Shot> shots) {
        File[] files = cacheDir == null ? null : cacheDir.listFiles();
        if (files == null) {
            return;
        }
        Set<String> wanted = new HashSet<>();
        for (Screenshots.Shot shot : shots) {
            wanted.add(cacheName(shot));
        }
        for (File file : files) {
            String name = file.getName();
            if (file.isFile() && (name.endsWith(".jpg") || name.endsWith(".tmp")) && !wanted.contains(name)) {
                file.delete();
            }
        }
    }

    private static void save(Pixels pixels, File target) throws IOException {
        File dir = target.getParentFile();
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        BufferedImage image = new BufferedImage(pixels.width, pixels.height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, pixels.width, pixels.height, pixels.argb, 0, pixels.width);
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("no JPEG writer");
        }
        ImageWriter writer = writers.next();
        // Written beside the file and moved over it, so a thumbnail is never read half written.
        File temp = new File(dir, target.getName() + ".tmp");
        try (ImageOutputStream out = ImageIO.createImageOutputStream(temp)) {
            if (out == null) {
                throw new IOException("cannot write " + temp);
            }
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(THUMB_QUALITY);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    /** {@code image} as opaque pixels of the given size. Big reductions go in halves, which keeps them smooth. */
    private static Pixels pixels(BufferedImage image, int width, int height) {
        BufferedImage current = image;
        while (current.getWidth() >= width * 2 && current.getHeight() >= height * 2
                && (current.getWidth() / 2 > width || current.getHeight() / 2 > height)) {
            current = draw(current, current.getWidth() / 2, current.getHeight() / 2);
        }
        if (current.getWidth() != width || current.getHeight() != height || current.getType() != BufferedImage.TYPE_INT_RGB) {
            current = draw(current, width, height);
        }
        // The image is ours alone by now, so its own array is handed on (a 4K picture is 33 MB of it).
        int[] argb = ((DataBufferInt) current.getRaster().getDataBuffer()).getData();
        if (argb.length != width * height) {
            argb = current.getRGB(0, 0, width, height, null, 0, width);
        }
        for (int i = 0; i < argb.length; i++) {
            argb[i] |= 0xFF000000;
        }
        return new Pixels(width, height, argb);
    }

    /** Draws onto a fresh RGB image; a screenshot's alpha channel (1.21 writes one) is dropped over black. */
    private static BufferedImage draw(BufferedImage source, int width, int height) {
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        if (source.getWidth() != width || source.getHeight() != height) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return out;
    }
}
