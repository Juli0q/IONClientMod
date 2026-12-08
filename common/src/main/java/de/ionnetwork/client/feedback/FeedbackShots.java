package de.ionnetwork.client.feedback;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Iterator;

/**
 * The screenshot that goes with a comment: the frame as it was when the player pressed the
 * feedback key, scaled to at most 1280 px wide and saved as JPEG, small enough for the service's
 * 1 MB request limit with the rest of the comment (under {@link #MAX_BASE64} characters).
 */
public final class FeedbackShots {

    public static final int MAX_BASE64 = 900_000;
    private static final int[][] TRIES = {{1280, 80}, {1280, 65}, {960, 60}, {720, 55}};

    private FeedbackShots() {
    }

    /** Base64 JPEG of {@code frame}, or null when even the smallest try is too big. */
    public static String encode(BufferedImage frame) throws IOException {
        for (int[] attempt : TRIES) {
            String data = Base64.getEncoder().encodeToString(jpeg(scaled(frame, attempt[0]), attempt[1] / 100f));
            if (data.length() <= MAX_BASE64) {
                return data;
            }
        }
        return null;
    }

    private static BufferedImage scaled(BufferedImage frame, int maxWidth) {
        int width = Math.min(maxWidth, frame.getWidth());
        int height = Math.max(1, Math.round(frame.getHeight() * (width / (float) frame.getWidth())));
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(frame, 0, 0, width, height, null);
        g.dispose();
        return out;
    }

    private static byte[] jpeg(BufferedImage image, float quality) throws IOException {
        Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName("jpeg");
        if (!writers.hasNext()) {
            throw new IOException("no JPEG writer");
        }
        ImageWriter writer = writers.next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
