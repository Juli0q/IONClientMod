package de.ionnetwork.client.screenshots;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.io.File;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The viewer's textures on 1.8.9: a thumbnail per screenshot that has been on screen (the least
 * recently drawn ones are let go beyond {@link #MAX_THUMBS}) and the one full picture being looked
 * at. The pixels come from {@link ScreenshotLoader}'s threads; uploading happens here, on the game
 * thread, a few per frame.
 *
 * <p>The textures are plain GL ones rather than {@code DynamicTexture}s, which keep a copy of
 * their pixels on the heap for as long as they live (33 MB for a 4K picture).
 */
public final class ShotTextures {

    private static final int MAX_THUMBS = 240;
    private static final int UPLOADS_PER_FRAME = 4;
    /** A full picture is never read larger than this, however large the window and whatever the card could take. */
    private static final int MAX_FULL_SIZE = 4096;

    /** A texture and the size of the picture in it. */
    public static final class Tex {
        public final int id;
        public final int width;
        public final int height;

        Tex(int id, int width, int height) {
            this.id = id;
            this.width = width;
            this.height = height;
        }
    }

    private final ScreenshotLoader loader;
    /** The most pixels per side a full picture may have. */
    private final int limit;
    private final Map<Screenshots.Shot, Tex> thumbs = new LinkedHashMap<>(64, 0.75F, true);
    /** Screenshots that could not be read; they are not asked for again. */
    private final Set<Screenshots.Shot> broken = new HashSet<>();
    private Screenshots.Shot fullShot;
    private Tex full;
    private boolean fullBroken;
    /** The size the full picture was last asked to fit. */
    private int fullWidth;
    private int fullHeight;
    private int capacity = MAX_THUMBS;
    private boolean closed;

    public ShotTextures(File gameDir) {
        limit = Math.min(MAX_FULL_SIZE, Math.max(1024, Minecraft.getGLMaximumTextureSize()));
        loader = new ScreenshotLoader(new File(new File(gameDir, "ionclient"), "screenshot-thumbs"), limit);
        loader.list(new File(gameDir, "screenshots"));
    }

    /** The folder's screenshots, newest first, or null while they are still being listed. */
    public List<Screenshots.Shot> shots() {
        return loader.shots();
    }

    /** Once per frame: turns what the loader finished into textures. */
    public void update() {
        ScreenshotLoader.Result result;
        for (int i = 0; i < UPLOADS_PER_FRAME && (result = loader.poll()) != null; i++) {
            if (result.full) {
                if (result.shot != fullShot || result.maxWidth != fullWidth || result.maxHeight != fullHeight) {
                    continue; // The player has moved on to another picture, or the window to another size.
                }
                if (result.pixels == null) {
                    fullBroken = true;
                } else {
                    Tex old = full;
                    full = upload(result.pixels);
                    if (old != null) {
                        TextureUtil.deleteTexture(old.id);
                    }
                }
                // A big upload is enough for one frame.
                break;
            }
            if (result.pixels == null) {
                broken.add(result.shot);
            } else {
                Tex old = thumbs.put(result.shot, upload(result.pixels));
                if (old != null) {
                    TextureUtil.deleteTexture(old.id);
                }
            }
        }
        Iterator<Tex> oldest = thumbs.values().iterator();
        while (thumbs.size() > capacity && oldest.hasNext()) {
            TextureUtil.deleteTexture(oldest.next().id);
            oldest.remove();
        }
    }

    /** Says how many thumbnails are on screen, so a very large window never lets go of ones it is showing. */
    public void showing(int tiles) {
        capacity = Math.max(MAX_THUMBS, tiles * 2);
    }

    /** The thumbnail of a screenshot that is on screen now, or null while it is being made (or cannot be). */
    public Tex thumb(Screenshots.Shot shot) {
        Tex tex = thumbs.get(shot);
        if (tex == null && !broken.contains(shot)) {
            loader.requestThumb(shot);
        }
        return tex;
    }

    /** The thumbnail if there is one already, without asking for it. */
    public Tex thumbIfLoaded(Screenshots.Shot shot) {
        return thumbs.get(shot);
    }

    public boolean broken(Screenshots.Shot shot) {
        return broken.contains(shot);
    }

    /**
     * The full picture of {@code shot}, read at the size that fits {@code maxWidth} x {@code maxHeight}
     * (the window, in real pixels), or null while it is being read (or cannot be, see
     * {@link #fullBroken}). When the window changes size the picture shown stays until the one
     * for the new size is there.
     */
    public Tex full(Screenshots.Shot shot, int maxWidth, int maxHeight) {
        maxWidth = Math.min(maxWidth, limit);
        maxHeight = Math.min(maxHeight, limit);
        if (shot != fullShot) {
            releaseFull();
            fullShot = shot;
        }
        if (maxWidth != fullWidth || maxHeight != fullHeight) {
            fullWidth = maxWidth;
            fullHeight = maxHeight;
            loader.requestFull(shot, maxWidth, maxHeight);
        }
        return full;
    }

    public boolean fullBroken() {
        return fullBroken;
    }

    public void releaseFull() {
        if (full != null) {
            TextureUtil.deleteTexture(full.id);
        }
        full = null;
        fullShot = null;
        fullBroken = false;
        fullWidth = 0;
        fullHeight = 0;
    }

    /** Frees every texture and stops the loader. The viewer is being left. */
    public void close() {
        closed = true;
        loader.close();
        releaseFull();
        for (Tex tex : thumbs.values()) {
            TextureUtil.deleteTexture(tex.id);
        }
        thumbs.clear();
    }

    public boolean closed() {
        return closed;
    }

    private static Tex upload(ScreenshotImages.Pixels pixels) {
        int id = TextureUtil.glGenTextures();
        TextureUtil.allocateTexture(id, pixels.width, pixels.height);
        TextureUtil.uploadTexture(id, pixels.argb, pixels.width, pixels.height);
        // Smooth, since a picture is hardly ever drawn at its own size, and clamped so its edges stay clean.
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return new Tex(id, pixels.width, pixels.height);
    }

    /**
     * Draws the part {@code u, v, uWidth, vHeight} (in picture pixels) of a texture into a rectangle
     * of the screen, which need not sit on whole GUI pixels.
     */
    public static void draw(Tex tex, double x, double y, double width, double height, double u, double v, double uWidth, double vHeight) {
        double u0 = u / tex.width;
        double u1 = (u + uWidth) / tex.width;
        double v0 = v / tex.height;
        double v1 = (v + vHeight) / tex.height;
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.bindTexture(tex.id);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer renderer = tessellator.getWorldRenderer();
        renderer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        renderer.pos(x, y + height, 0.0).tex(u0, v1).endVertex();
        renderer.pos(x + width, y + height, 0.0).tex(u1, v1).endVertex();
        renderer.pos(x + width, y, 0.0).tex(u1, v0).endVertex();
        renderer.pos(x, y, 0.0).tex(u0, v0).endVertex();
        tessellator.draw();
    }

    /** The whole picture. */
    public static void draw(Tex tex, double x, double y, double width, double height) {
        draw(tex, x, y, width, height, 0, 0, tex.width, tex.height);
    }
}
