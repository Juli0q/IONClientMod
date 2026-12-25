package de.ionnetwork.client.capes;

import de.ionnetwork.client.IonBrand;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.UUID;

/**
 * Asks a {@link IonCapeSource service} for a player's cape over HTTP.
 *
 * <p>What is sent is the player's name (OptiFine) or UUID (LabyMod, MinecraftCapes) in the address,
 * and nothing else. A player without a cape is a 404, or for MinecraftCapes a profile that names no
 * cape; an image that cannot be read counts as no cape as well. Only a service that cannot be asked
 * (no connection, a timeout, an error status) is an exception, which makes {@link IonCapeCache}
 * leave it alone for a while.
 */
public final class IonCapeDownload {

    private static final int TIMEOUT_MILLIS = 5000;
    /** Real capes are a few kilobytes; an HD one a few hundred. */
    private static final int MAX_IMAGE_BYTES = 2 * 1024 * 1024;
    /** A MinecraftCapes profile still carries its textures inline, so it is larger than it looks. */
    private static final int MAX_PROFILE_BYTES = 4 * 1024 * 1024;

    private IonCapeDownload() {
    }

    public static IonCapeImage fetch(IonCapeSource source, UUID id, String name) throws IOException {
        String url = source.url(id, name);
        if (source == IonCapeSource.MINECRAFT_CAPES) {
            byte[] profile = get(url, MAX_PROFILE_BYTES);
            url = profile == null ? null : IonCapeSource.minecraftCapesImage(new String(profile, StandardCharsets.UTF_8));
            if (url == null) {
                return null;
            }
        }
        byte[] image = get(url, MAX_IMAGE_BYTES);
        return image == null ? null : decode(image);
    }

    /** The body of a 200 answer; null for a 404, or a body over {@code limit}. */
    private static byte[] get(String url, int limit) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        try {
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            connection.setRequestProperty("User-Agent", "IONClient/" + IonBrand.SERVER_ADDRESS);
            int status = connection.getResponseCode();
            if (status == 404) {
                return null;
            }
            if (status != 200) {
                throw new IOException(url + " answered " + status);
            }
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) >= 0) {
                    if (out.size() + read > limit) {
                        return null;
                    }
                    out.write(buffer, 0, read);
                }
                return out.toByteArray();
            }
        } finally {
            connection.disconnect();
        }
    }

    /** Reads a PNG onto its cape canvas; null when it is not an image a cape could be. */
    static IonCapeImage decode(byte[] png) {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(png))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                // The size is checked before any pixel is decoded, and of an animated strip only the
                // first frame is read.
                int width = reader.getWidth(0);
                int rows = IonCapeImage.firstFrameRows(width, reader.getHeight(0));
                if (width > IonCapeImage.MAX_SOURCE_SIZE || rows > IonCapeImage.MAX_SOURCE_SIZE) {
                    return null;
                }
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceRegion(new Rectangle(0, 0, width, rows));
                BufferedImage image = reader.read(0, param);
                return IonCapeImage.fit(image.getRGB(0, 0, width, rows, null, 0, width), width, rows);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }
}
