package de.ionnetwork.client.textures;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.imageio.ImageIO;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Builds a 1.8.9 resource pack from a modern client jar, by the table in
 * {@code assets/ionclient/modern_textures/mapping.txt}: block and item textures renamed back to
 * their 1.8.9 paths, entity and other textures whose layout did not change, and the atlases 1.8.9
 * still has (HUD icons, widgets, particles) put together from the sprites modern versions split
 * them into.
 *
 * <p>Pure Java (no Minecraft classes): 1.8.9's own textures are read through {@link Legacy}, so
 * the game answers from its default pack and a test can answer from a 1.8.9 jar.
 */
public final class ModernTexturePack {

    /** Bump when the converter's output changes for the same jar and table. */
    private static final int REVISION = 4;
    private static final String MAPPING = "/assets/ionclient/modern_textures/mapping.txt";
    private static final String TEXTURES = "assets/minecraft/textures/";
    private static final Pattern FRAMES = Pattern.compile("(.*)\\{(\\d+)\\.\\.(\\d+)}");

    /** 1.8.9's own textures. */
    public interface Legacy {
        /** The texture at {@code path} below textures/, without ".png", or null when 1.8.9 has none. */
        InputStream open(String path) throws IOException;
    }

    private ModernTexturePack() {
    }

    /** Identifies the output of this converter, table and source jar; stored as the zip's comment. */
    public static String stamp() throws IOException {
        byte[] table = mappingText().getBytes(StandardCharsets.UTF_8);
        String hash = ModernTextureSource.hex(ModernTextureSource.sha1().digest(table)).substring(0, 12);
        return "ionclient-modern-textures " + ModernTextureSource.VERSION + " r" + REVISION + " " + hash;
    }

    /**
     * Writes the pack to {@code out}.
     *
     * @return the number of textures written
     */
    public static int build(ZipFile modern, Legacy legacy, OutputStream out) throws IOException {
        Map<String, Rule> rules = rules(modern, legacy);
        int written = 0;
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.setComment(stamp());
            put(zip, "pack.mcmeta", ("{\"pack\":{\"pack_format\":1,\"description\":\"Textures from Minecraft "
                    + ModernTextureSource.VERSION + "\\n\\u00a77Converted by ION Client\"}}").getBytes(StandardCharsets.UTF_8));
            ZipEntry icon = modern.getEntry("pack.png");
            if (icon != null) {
                put(zip, "pack.png", read(modern, icon));
            }
            for (Map.Entry<String, Rule> entry : rules.entrySet()) {
                if (convert(modern, legacy, entry.getKey(), entry.getValue(), zip)) {
                    written++;
                }
            }
        }
        return written;
    }

    /** The table's rules, plus same-name rules for every 1.8.9 block and item texture the table doesn't mention. */
    static Map<String, Rule> rules(ZipFile modern, Legacy legacy) throws IOException {
        Map<String, Rule> rules = new LinkedHashMap<>();
        List<String> listed = new ArrayList<>();
        Rule composing = null;
        for (String raw : mappingText().split("\n")) {
            String line = raw.replaceFirst("#.*", "").trim();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("+")) {
                if (composing == null) {
                    throw new IOException("mapping: a '+' line outside a compose rule: " + line);
                }
                composing.pastes.add(Paste.parse(line.substring(1).trim().split("\\s+")));
                continue;
            }
            int equals = line.indexOf('=');
            String path = line.substring(0, equals).trim();
            String[] target = line.substring(equals + 1).trim().split("\\s+");
            listed.add(path);
            composing = null;
            if (target[0].equals("compose")) {
                composing = new Rule(null, target.length > 1 && target[1].equals("empty"));
                rules.put(path, composing);
            } else if (!target[0].equals("-")) {
                Rule rule = new Rule(target[0], false);
                for (int i = 1; i < target.length; i++) {
                    if (target[i].equals("tint")) {
                        rule.tint = parseFloats(target[++i]);
                    } else if (target[i].equals("mask")) {
                        rule.mask = true;
                    } else {
                        rule.transform = Transform.of(target[i]);
                    }
                }
                rules.put(path, rule);
            }
        }
        Enumeration<? extends ZipEntry> entries = modern.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            for (String[] folder : new String[][]{{"block/", "blocks/"}, {"item/", "items/"}}) {
                String prefix = TEXTURES + folder[0];
                if (name.startsWith(prefix) && name.endsWith(".png") && name.indexOf('/', prefix.length()) < 0) {
                    String base = name.substring(prefix.length(), name.length() - ".png".length());
                    String path = folder[1] + base;
                    if (!listed.contains(path) && exists(legacy, path)) {
                        rules.put(path, new Rule(folder[0] + base, false));
                    }
                }
            }
        }
        return rules;
    }

    private static boolean exists(Legacy legacy, String path) throws IOException {
        try (InputStream in = legacy.open(path)) {
            return in != null;
        }
    }

    private static boolean convert(ZipFile modern, Legacy legacy, String path, Rule rule, ZipOutputStream zip) throws IOException {
        List<String> frames = rule.compose ? Collections.<String>emptyList() : rule.frames();
        BufferedImage image;
        if (rule.compose) {
            image = compose(modern, legacy, path, rule);
        } else {
            image = frames.size() > 1 ? stitch(modern, frames) : readImage(modern, frames.get(0));
        }
        if (image == null) {
            return false;
        }
        if (rule.tint != null) {
            tint(image, rule.tint);
        }
        if (rule.mask) {
            mask(image);
        }
        if (rule.transform != null) {
            image = rule.transform.apply(image);
        }
        // Always re-encoded: modern textures are often grey or palette PNGs, 1.8.9's are all RGBA.
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(image, "png", png);
        put(zip, TEXTURES + path + ".png", png.toByteArray());

        // A block or item strip taller than wide is an animation; 1.8.9 needs the .mcmeta next to it
        // to read it as one. Elsewhere (rain, beams) a tall texture is just tall.
        boolean atlas = path.startsWith("blocks/") || path.startsWith("items/");
        if (atlas && image.getHeight() > image.getWidth()) {
            put(zip, TEXTURES + path + ".png.mcmeta", animation(modern, frames.size() == 1 ? frames.get(0) : null));
        }
        // 1.8.9 reads a texture's settings from the pack the texture comes from, so the ones its own
        // .mcmeta files carry have to be repeated here. Without clamp the entity shadow tiles across
        // every block under the entity; without blur the vignette and pumpkin overlay turn blocky.
        String settings = textureSettings(path);
        if (settings != null) {
            put(zip, TEXTURES + path + ".png.mcmeta", ("{\"texture\":{" + settings + "}}").getBytes(StandardCharsets.UTF_8));
        }
        return true;
    }

    /** The texture section of 1.8.9's own .mcmeta for {@code path}, or null when it has none. */
    static String textureSettings(String path) {
        if (path.equals("misc/shadow")) {
            return "\"clamp\":true";
        }
        if (path.equals("misc/vignette") || path.equals("misc/pumpkinblur") || path.equals("misc/enchanted_item_glint")) {
            return "\"blur\":true";
        }
        return null;
    }

    /**
     * 1.8.9's own texture (or an empty one of its size) with modern sprites pasted over it, so
     * whatever the table doesn't place keeps its vanilla look. Null when any sprite is missing or
     * falls outside the texture: then the texture stays vanilla rather than half converted.
     */
    private static BufferedImage compose(ZipFile modern, Legacy legacy, String path, Rule rule) throws IOException {
        BufferedImage base;
        try (InputStream in = legacy.open(path)) {
            if (in == null) {
                return null;
            }
            base = toArgb(ImageIO.read(in));
        }
        if (base == null) {
            return null;
        }
        if (rule.empty) {
            base = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB);
        }
        for (Paste paste : rule.pastes) {
            BufferedImage sprite = readImage(modern, paste.source);
            if (sprite == null) {
                return null;
            }
            if (paste.crop != null) {
                int[] c = paste.crop;
                if (c[0] + c[2] > sprite.getWidth() || c[1] + c[3] > sprite.getHeight()) {
                    return null;
                }
                sprite = sprite.getSubimage(c[0], c[1], c[2], c[3]);
            }
            if (paste.transform != null) {
                sprite = paste.transform.apply(sprite);
            }
            int w = sprite.getWidth();
            int h = sprite.getHeight();
            if (paste.x + w > base.getWidth() || paste.y + h > base.getHeight()) {
                return null;
            }
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int argb = sprite.getRGB(x, y);
                    base.setRGB(paste.x + x, paste.y + y, paste.over ? over(argb, base.getRGB(paste.x + x, paste.y + y)) : argb);
                }
            }
        }
        return base;
    }

    /** {@code top} drawn over {@code bottom}, both straight (not premultiplied) ARGB. */
    private static int over(int top, int bottom) {
        int ta = top >>> 24;
        if (ta == 255) {
            return top;
        }
        if (ta == 0) {
            return bottom;
        }
        int ba = bottom >>> 24;
        int a = ta + ba * (255 - ta) / 255;
        int out = a << 24;
        for (int shift = 0; shift <= 16; shift += 8) {
            int t = (top >> shift) & 0xFF;
            int b = (bottom >> shift) & 0xFF;
            out |= ((t * ta + b * ba * (255 - ta) / 255) / a) << shift;
        }
        return out;
    }

    /**
     * A banner pattern as 1.8.9 reads it: an opaque grey mask whose brightness is the coverage.
     * Modern patterns are white with the coverage in their alpha.
     */
    private static void mask(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int a = image.getRGB(x, y) >>> 24;
                image.setRGB(x, y, 0xFF000000 | (a << 16) | (a << 8) | a);
            }
        }
    }

    /** The modern texture's animation section alone; its other sections are unknown to 1.8.9. */
    private static byte[] animation(ZipFile modern, String path) throws IOException {
        JsonElement animation = null;
        ZipEntry meta = path == null ? null : modern.getEntry(TEXTURES + path + ".png.mcmeta");
        if (meta != null) {
            try (InputStream in = modern.getInputStream(meta)) {
                JsonElement parsed = new JsonParser().parse(new InputStreamReader(in, StandardCharsets.UTF_8));
                if (parsed.isJsonObject()) {
                    animation = parsed.getAsJsonObject().get("animation");
                }
            }
        }
        JsonObject out = new JsonObject();
        out.add("animation", animation != null && animation.isJsonObject() ? animation : new JsonObject());
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static BufferedImage stitch(ZipFile modern, List<String> frames) throws IOException {
        List<BufferedImage> images = new ArrayList<>();
        for (String frame : frames) {
            BufferedImage image = readImage(modern, frame);
            if (image == null) {
                return null;
            }
            images.add(image);
        }
        int width = images.get(0).getWidth();
        int height = images.get(0).getHeight();
        BufferedImage strip = new BufferedImage(width, height * images.size(), BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < images.size(); i++) {
            BufferedImage frame = images.get(i);
            if (frame.getWidth() != width || frame.getHeight() != height) {
                return null;
            }
            strip.setRGB(0, i * height, width, height, frame.getRGB(0, 0, width, height, null, 0, width), 0, width);
        }
        return strip;
    }

    private static void tint(BufferedImage image, float[] tint) {
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * tint[0]));
                int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * tint[1]));
                int b = Math.min(255, Math.round((argb & 0xFF) * tint[2]));
                image.setRGB(x, y, (argb & 0xFF000000) | (r << 16) | (g << 8) | b);
            }
        }
    }

    /** The texture {@code path} ({@code block/stone}) with the colours and holes the modern game shows, or null. */
    public static BufferedImage readImage(ZipFile modern, String path) throws IOException {
        ZipEntry entry = modern.getEntry(TEXTURES + path + ".png");
        if (entry == null) {
            return null;
        }
        byte[] png = read(modern, entry);
        BufferedImage read = ImageIO.read(new ByteArrayInputStream(png));
        if (read == null) {
            return null;
        }
        BufferedImage argb = new BufferedImage(read.getWidth(), read.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Raster raster = read.getRaster();
        boolean grey = read.getColorModel().getColorSpace().getType() == ColorSpace.TYPE_GRAY;
        if (grey) {
            // Java treats grey PNGs as linear and brightens them when converting to sRGB (1.8.9's own
            // loader does the same), so take the stored values as they are.
            int max = (1 << read.getColorModel().getComponentSize(0)) - 1;
            boolean alpha = raster.getNumBands() > 1;
            for (int y = 0; y < read.getHeight(); y++) {
                for (int x = 0; x < read.getWidth(); x++) {
                    int value = raster.getSample(x, y, 0) * 255 / max;
                    int a = alpha ? raster.getSample(x, y, 1) * 255 / max : 255;
                    argb.setRGB(x, y, (a << 24) | (value << 16) | (value << 8) | value);
                }
            }
        } else {
            // A straight copy: drawing would blend translucent pixels onto the empty canvas and round them.
            int width = read.getWidth();
            argb.setRGB(0, 0, width, read.getHeight(), read.getRGB(0, 0, width, read.getHeight(), null, 0, width), 0, width);
        }

        // Grey and RGB PNGs can mark one colour transparent (tRNS); Java 8 ignores that, so apply it here.
        int[] key = transparentKey(png);
        if (key != null && !read.getColorModel().hasAlpha() && raster.getNumBands() == key.length) {
            for (int y = 0; y < read.getHeight(); y++) {
                for (int x = 0; x < read.getWidth(); x++) {
                    boolean match = true;
                    for (int band = 0; band < key.length && match; band++) {
                        match = raster.getSample(x, y, band) == key[band];
                    }
                    if (match) {
                        argb.setRGB(x, y, argb.getRGB(x, y) & 0x00FFFFFF);
                    }
                }
            }
        }
        return argb;
    }

    /**
     * The texture {@code path} as a PNG file 1.8.9 reads the way the modern game does: the original
     * file where the two agree, which is nearly always, otherwise {@link #readImage}'s result.
     */
    public static byte[] readPng(ZipFile modern, String path) throws IOException {
        ZipEntry entry = modern.getEntry(TEXTURES + path + ".png");
        if (entry == null) {
            return null;
        }
        byte[] png = read(modern, entry);
        int colorType = png.length > 25 ? png[25] & 0xFF : -1;
        boolean grey = colorType == 0 || colorType == 4;
        if (!grey && transparentKey(png) == null) {
            return png;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(readImage(modern, path), "png", out);
        return out.toByteArray();
    }

    /** The tRNS colour key of a grey (one sample) or RGB (three samples) PNG, or null when it has none. */
    static int[] transparentKey(byte[] png) {
        if (png.length < 33) {
            return null;
        }
        int colorType = png[25] & 0xFF;
        if (colorType != 0 && colorType != 2) {
            return null;
        }
        int offset = 8;
        while (offset + 8 <= png.length) {
            int length = ((png[offset] & 0xFF) << 24) | ((png[offset + 1] & 0xFF) << 16)
                    | ((png[offset + 2] & 0xFF) << 8) | (png[offset + 3] & 0xFF);
            String type = new String(png, offset + 4, 4, StandardCharsets.US_ASCII);
            if (type.equals("tRNS")) {
                int samples = colorType == 0 ? 1 : 3;
                if (length < samples * 2 || offset + 8 + samples * 2 > png.length) {
                    return null;
                }
                int[] key = new int[samples];
                for (int i = 0; i < samples; i++) {
                    key[i] = ((png[offset + 8 + i * 2] & 0xFF) << 8) | (png[offset + 9 + i * 2] & 0xFF);
                }
                return key;
            }
            if (type.equals("IDAT") || length < 0) {
                return null;
            }
            offset += 12 + length;
        }
        return null;
    }

    private static BufferedImage toArgb(BufferedImage read) {
        if (read == null) {
            return null;
        }
        BufferedImage argb = new BufferedImage(read.getWidth(), read.getHeight(), BufferedImage.TYPE_INT_ARGB);
        int width = read.getWidth();
        argb.setRGB(0, 0, width, read.getHeight(), read.getRGB(0, 0, width, read.getHeight(), null, 0, width), 0, width);
        return argb;
    }

    private static int[] parseInts(String value) {
        String[] parts = value.split(",");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            out[i] = Integer.parseInt(parts[i]);
        }
        return out;
    }

    private static float[] parseFloats(String value) {
        String[] parts = value.split(",");
        return new float[]{Float.parseFloat(parts[0]), Float.parseFloat(parts[1]), Float.parseFloat(parts[2])};
    }

    private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(data);
        zip.closeEntry();
    }

    static byte[] read(ZipFile zip, ZipEntry entry) throws IOException {
        try (InputStream in = zip.getInputStream(entry)) {
            return readAll(in);
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int read;
        while ((read = in.read(buffer)) >= 0) {
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static String mappingText() throws IOException {
        InputStream in = ModernTexturePack.class.getResourceAsStream(MAPPING);
        if (in == null) {
            throw new IOException(MAPPING + " is missing from the jar");
        }
        try {
            return new String(readAll(in), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }

    /**
     * One 1.8.9 texture's source: a modern path, or a {from..to} range of frames, with an optional
     * tint, mask conversion and transform; or a composition of pasted sprites.
     */
    static final class Rule {
        final String target;
        final boolean compose;
        final boolean empty;
        final List<Paste> pastes = new ArrayList<>();
        float[] tint;
        boolean mask;
        Transform transform;

        /** @param target the modern path, or null for a composition */
        Rule(String target, boolean empty) {
            this.target = target;
            this.compose = target == null;
            this.empty = empty;
        }

        List<String> frames() {
            Matcher range = FRAMES.matcher(target);
            if (!range.matches()) {
                return Collections.singletonList(target);
            }
            int digits = range.group(2).length();
            List<String> frames = new ArrayList<>();
            for (int i = Integer.parseInt(range.group(2)); i <= Integer.parseInt(range.group(3)); i++) {
                frames.add(range.group(1) + String.format("%0" + digits + "d", i));
            }
            return frames;
        }
    }

    /** {@code <modern path>[@x,y,w,h] <x>,<y> [transform] [over]}: one sprite placed in a composition. */
    static final class Paste {
        String source;
        int[] crop;
        int x;
        int y;
        Transform transform;
        boolean over;

        static Paste parse(String[] tokens) throws IOException {
            if (tokens.length < 2) {
                throw new IOException("mapping: a '+' line needs a sprite and a position");
            }
            Paste paste = new Paste();
            int at = tokens[0].indexOf('@');
            paste.source = at < 0 ? tokens[0] : tokens[0].substring(0, at);
            if (at >= 0) {
                paste.crop = parseInts(tokens[0].substring(at + 1));
            }
            int[] position = parseInts(tokens[1]);
            paste.x = position[0];
            paste.y = position[1];
            for (int i = 2; i < tokens.length; i++) {
                if (tokens[i].equals("over")) {
                    paste.over = true;
                } else {
                    paste.transform = Transform.of(tokens[i]);
                }
            }
            return paste;
        }
    }

    /** Flips and quarter turns (clockwise). */
    enum Transform {
        FLIPV, FLIPH, ROT90, ROT180, ROT270;

        static Transform of(String name) throws IOException {
            for (Transform transform : values()) {
                if (transform.name().equalsIgnoreCase(name)) {
                    return transform;
                }
            }
            throw new IOException("mapping: unknown word '" + name + "'");
        }

        BufferedImage apply(BufferedImage in) {
            int w = in.getWidth();
            int h = in.getHeight();
            boolean turned = this == ROT90 || this == ROT270;
            BufferedImage out = new BufferedImage(turned ? h : w, turned ? w : h, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < out.getHeight(); y++) {
                for (int x = 0; x < out.getWidth(); x++) {
                    int sx;
                    int sy;
                    switch (this) {
                        case FLIPV: sx = x; sy = h - 1 - y; break;
                        case FLIPH: sx = w - 1 - x; sy = y; break;
                        case ROT90: sx = y; sy = h - 1 - x; break;
                        case ROT180: sx = w - 1 - x; sy = h - 1 - y; break;
                        default: sx = w - 1 - y; sy = x; break;
                    }
                    out.setRGB(x, y, in.getRGB(sx, sy));
                }
            }
            return out;
        }
    }
}
