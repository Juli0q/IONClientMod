package de.ionnetwork.client.screenshots;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ionnetwork.client.IonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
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
 * The viewer's textures on 1.21.1: a thumbnail per screenshot that has been on screen (the least
 * recently drawn ones are let go beyond {@link #MAX_THUMBS}) and the one full picture being looked
 * at. The pixels come from {@link ScreenshotLoader}'s threads; uploading happens here, on the
 * render thread, a few per frame.
 *
 * <p>The pixels go to the card straight from the loader's array. A {@code DynamicTexture} would
 * want them copied into a {@code NativeImage} one by one first and then keeps that copy for as long
 * as it lives (33 MB for a 4K picture).
 */
public final class ShotTextures {

    private static final int MAX_THUMBS = 240;
    private static final int UPLOADS_PER_FRAME = 4;
    /** A full picture is never read larger than this, however large the window and whatever the card could take. */
    private static final int MAX_FULL_SIZE = 4096;

    /** A texture and the size of the picture in it. */
    public static final class Tex {
        public final ResourceLocation id;
        public final int width;
        public final int height;

        Tex(ResourceLocation id, int width, int height) {
            this.id = id;
            this.width = width;
            this.height = height;
        }
    }

    /** A texture filled once from decoded pixels; the texture manager frees it with the rest on release. */
    private static final class Picture extends AbstractTexture {

        Picture(ScreenshotImages.Pixels pixels) {
            TextureUtil.prepareImage(getId(), pixels.width, pixels.height);
            GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
            // 0xAARRGGBB ints, as the loader hands them over.
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, pixels.width, pixels.height, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
                    pixels.argb);
            // Smooth, since a picture is hardly ever drawn at its own size, and clamped so its edges stay clean.
            setFilter(true, false);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        }

        @Override
        public void load(ResourceManager manager) {
            // Nothing to load: the picture is not a resource.
        }
    }

    private static int nextId;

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
        limit = Math.min(MAX_FULL_SIZE, Math.max(1024, RenderSystem.maxSupportedTextureSize()));
        loader = new ScreenshotLoader(new File(new File(gameDir, "ionclient"), "screenshot-thumbs"), limit);
        loader.list(ScreenshotsClient.folder());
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
                        release(old);
                    }
                }
                // A big upload is enough for one frame.
                break;
            }
            if (result.pixels == null) {
                broken.add(result.shot);
            } else {
                release(thumbs.put(result.shot, upload(result.pixels)));
            }
        }
        Iterator<Tex> oldest = thumbs.values().iterator();
        while (thumbs.size() > capacity && oldest.hasNext()) {
            release(oldest.next());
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
        release(full);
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
            release(tex);
        }
        thumbs.clear();
    }

    public boolean closed() {
        return closed;
    }

    private static Tex upload(ScreenshotImages.Pixels pixels) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(IonClient.MOD_ID, "screenshots/" + nextId++);
        Minecraft.getInstance().getTextureManager().register(id, new Picture(pixels));
        return new Tex(id, pixels.width, pixels.height);
    }

    private static void release(Tex tex) {
        if (tex != null) {
            Minecraft.getInstance().getTextureManager().release(tex.id);
        }
    }

    /**
     * Draws the part {@code u, v, uWidth, vHeight} (in picture pixels) of a texture into a rectangle
     * of the screen, which need not sit on whole GUI pixels.
     */
    public static void draw(GuiGraphics graphics, Tex tex, double x, double y, double width, double height, int u, int v, int uWidth, int vHeight) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0);
        graphics.pose().scale((float) (width / uWidth), (float) (height / vHeight), 1.0F);
        graphics.blit(tex.id, 0, 0, uWidth, vHeight, u, v, uWidth, vHeight, tex.width, tex.height);
        graphics.pose().popPose();
    }

    /** The whole picture. */
    public static void draw(GuiGraphics graphics, Tex tex, double x, double y, double width, double height) {
        draw(graphics, tex, x, y, width, height, 0, 0, tex.width, tex.height);
    }
}
