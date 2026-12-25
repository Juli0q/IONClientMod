package de.ionnetwork.client.hud;

import de.ionnetwork.client.IonBossBarProtocol;
import de.ionnetwork.client.IonBossBars;
import de.ionnetwork.client.IonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.entity.boss.BossStatus;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * Draws {@link IonBossBars} the way 1.9 and later do: from the top, each with its title above it,
 * until a third of the screen is used.
 *
 * <p>1.8.9 only has a pink bar. The other colours are that bar from the player's own resource pack
 * with its pink taken out and the bar's colour put in, so they match whatever pack is in use and
 * no texture has to ship. Pink bars are the pack's bar untouched.
 */
public final class IonBossBarHud {

    private static final ResourceLocation ICONS = new ResourceLocation("textures/gui/icons.png");
    private static final int WIDTH = 182;
    private static final int HEIGHT = 5;
    /** Where the empty and the filled pink bar sit in icons.png. */
    private static final int EMPTY_V = 74;
    private static final int FILLED_V = 79;
    private static final int FIRST_Y = 12;
    /** A bar and the title above the next one. */
    private static final int STEP = 10 + 9;
    /** Pink, blue, red, green, yellow, purple, white: the fill colours of the modern bars. */
    private static final int[] COLORS = {0xEC00B8, 0x00B7EC, 0xEC3500, 0x1DEC00, 0xE9EC00, 0x7B00EC, 0xECECEC};
    private static final int NOTCH = 0x80000000;

    /** The pack's bar in shades of grey, empty above filled, or null until it is first needed. */
    private static DynamicTexture grey;
    private static boolean listening;

    private IonBossBarHud() {
    }

    /** Draws the bars. Called while the HUD is drawn, after the game's own boss bar. */
    public static void draw(Minecraft mc, ScaledResolution resolution) {
        if (IonBossBars.isEmpty()) {
            return;
        }
        FontRenderer font = mc.fontRendererObj;
        int screenWidth = resolution.getScaledWidth();
        int x = screenWidth / 2 - WIDTH / 2;
        // The game's own bar, a wither or dragon nearby, keeps the first place.
        int y = BossStatus.bossName != null && BossStatus.statusBarTime > 0 ? FIRST_Y + STEP : FIRST_Y;
        long now = System.currentTimeMillis();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        for (IonBossBars.Bar bar : IonBossBars.bars()) {
            int filled = (int) (bar.health(now) * (WIDTH + 1));
            drawBar(mc, x, y, bar.color, Math.min(filled, WIDTH));
            drawNotches(x, y, IonBossBarProtocol.segments(bar.notches));
            String title = bar.title;
            font.drawStringWithShadow(title, screenWidth / 2 - font.getStringWidth(title) / 2, y - 9, 0xFFFFFF);
            y += STEP;
            if (y >= resolution.getScaledHeight() / 3) {
                break;
            }
        }
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.disableBlend();
        mc.getTextureManager().bindTexture(Gui.icons);
    }

    private static void drawBar(Minecraft mc, int x, int y, int color, int filled) {
        DynamicTexture tinted = color == 0 ? null : grey(mc);
        if (tinted == null) {
            // Pink, or a pack whose icons could not be read: the game's own bar.
            GlStateManager.color(1, 1, 1, 1);
            mc.getTextureManager().bindTexture(Gui.icons);
            Gui.drawModalRectWithCustomSizedTexture(x, y, 0, EMPTY_V, WIDTH, HEIGHT, 256, 256);
            if (filled > 0) {
                Gui.drawModalRectWithCustomSizedTexture(x, y, 0, FILLED_V, filled, HEIGHT, 256, 256);
            }
            return;
        }
        int rgb = COLORS[color];
        GlStateManager.color((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 1);
        GlStateManager.bindTexture(tinted.getGlTextureId());
        Gui.drawModalRectWithCustomSizedTexture(x, y, 0, 0, WIDTH, HEIGHT, WIDTH, HEIGHT * 2);
        if (filled > 0) {
            Gui.drawModalRectWithCustomSizedTexture(x, y, 0, HEIGHT, filled, HEIGHT, WIDTH, HEIGHT * 2);
        }
    }

    /** The lines that cut a bar into {@code segments}. */
    private static void drawNotches(int x, int y, int segments) {
        for (int segment = 1; segment < segments; segment++) {
            int at = x + Math.round((float) WIDTH * segment / segments);
            Gui.drawRect(at, y, at + 1, y + HEIGHT, NOTCH);
        }
        if (segments > 1) {
            // drawRect leaves blending off and its own colour set.
            GlStateManager.enableBlend();
        }
    }

    private static DynamicTexture grey(Minecraft mc) {
        if (!listening) {
            listening = true;
            IResourceManager resources = mc.getResourceManager();
            if (resources instanceof IReloadableResourceManager) {
                // Another pack, another bar.
                ((IReloadableResourceManager) resources).registerReloadListener(new IResourceManagerReloadListener() {
                    @Override
                    public void onResourceManagerReload(IResourceManager manager) {
                        if (grey != null) {
                            grey.deleteGlTexture();
                            grey = null;
                        }
                    }
                });
            }
        }
        if (grey == null) {
            grey = readGrey(mc);
        }
        return grey;
    }

    /**
     * The empty and the filled bar of icons.png as brightness only, scaled so the brightest point of
     * the filled bar is white: multiplied by a colour that gives a bar of that colour, shaded as the
     * pack shades its pink one.
     */
    private static DynamicTexture readGrey(Minecraft mc) {
        InputStream in = null;
        try {
            in = mc.getResourceManager().getResource(ICONS).getInputStream();
            BufferedImage icons = TextureUtil.readBufferedImage(in);
            int scale = Math.max(1, icons.getWidth() / 256);
            int width = WIDTH * scale;
            int height = HEIGHT * 2 * scale;
            int[] pixels = new int[width * height];
            icons.getRGB(0, EMPTY_V * scale, width, height, pixels, 0, width);
            int brightest = 1;
            for (int pixel : pixels) {
                brightest = Math.max(brightest, brightness(pixel));
            }
            DynamicTexture texture = new DynamicTexture(width, height);
            int[] out = texture.getTextureData();
            for (int index = 0; index < pixels.length; index++) {
                int value = brightness(pixels[index]) * 255 / brightest;
                out[index] = pixels[index] & 0xFF000000 | value << 16 | value << 8 | value;
            }
            texture.updateDynamicTexture();
            return texture;
        } catch (Exception e) {
            IonClient.LOGGER.warn("Could not read the boss bar from icons.png; coloured bars are drawn pink", e);
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                    // nothing to do about a failed close
                }
            }
        }
    }

    private static int brightness(int argb) {
        return Math.max(argb >> 16 & 0xFF, Math.max(argb >> 8 & 0xFF, argb & 0xFF));
    }
}
