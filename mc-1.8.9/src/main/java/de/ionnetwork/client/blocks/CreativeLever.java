package de.ionnetwork.client.blocks;

import net.minecraft.item.ItemStack;
import net.minecraft.inventory.Container;
import de.ionnetwork.client.mixin.CreativeContainerAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * The lever on the right edge of the creative inventory: up lists every block the server has, down
 * only those of 1.8. It is a small tab in the inventory's own style with the version on it and the
 * game's lever, seen from the front, so the handle shortens as it swings past.
 */
public final class CreativeLever {

    /** What the mixin adds to the creative inventory. */
    public interface Screen {
        /** Rebuilds the list of items. */
        void ionclient$refreshItems();

        /** Opens {@code tab} (null: stays on the current one) and scrolls to {@code scroll}, 0 to 1. For the self-test. */
        void ionclient$show(CreativeTabs tab, float scroll);
    }

    private static final int WIDTH = 29;
    private static final int HEIGHT = 36;
    /** The panel's edge runs under the inventory's rounded one. */
    private static final int OVERLAP = 3;
    private static final int TOP = 50;
    private static final int TEXT = 0xFF404040;
    private static final float SWING_MILLIS = 120;

    /** 1 up, -1 down. */
    private static float handle = Float.NaN;
    private static long lastFrame;

    private CreativeLever() {
    }

    private static int left(int guiLeft, int guiWidth) {
        return guiLeft + guiWidth - OVERLAP;
    }

    public static boolean contains(int guiLeft, int guiTop, int guiWidth, int mouseX, int mouseY) {
        int x = left(guiLeft, guiWidth);
        int y = guiTop + TOP;
        return BlockView.offersItems() && mouseX >= x + OVERLAP && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
    }

    public static void pull() {
        boolean modern = !BlockView.listsModern();
        BlockView.choose(modern);
        Minecraft.getMinecraft().getSoundHandler().playSound(
                PositionedSoundRecord.create(new ResourceLocation("random.click"), modern ? 0.6F : 0.5F));
    }

    /** The view or the list of items changed; an open creative inventory shows it at once. */
    static void refresh() {
        Object screen = Minecraft.getMinecraft().currentScreen;
        if (screen instanceof Screen) {
            ((Screen) screen).ionclient$refreshItems();
        }
    }

    public static List<String> tooltip() {
        List<String> lines = new ArrayList<String>();
        if (BlockView.listsModern()) {
            lines.add(BlockView.version() + " blocks");
            lines.add("\u00a77Click to list only 1.8 blocks");
        } else {
            lines.add("1.8 blocks");
            lines.add("\u00a77Click to list all " + BlockView.version() + " blocks");
        }
        return lines;
    }

    public static void draw(int guiLeft, int guiTop, int guiWidth) {
        if (!BlockView.offersItems()) {
            return;
        }
        boolean modern = BlockView.listsModern();
        int x = left(guiLeft, guiWidth);
        int y = guiTop + TOP;
        GlStateManager.disableLighting();
        GlStateManager.color(1, 1, 1, 1);
        drawPanel(x, y);

        FontRenderer font = Minecraft.getMinecraft().fontRendererObj;
        int middle = x + (OVERLAP + WIDTH) / 2 - 1;
        String label = font.trimStringToWidth(modern ? BlockView.version() : "1.8", WIDTH - OVERLAP - 2);
        font.drawString(label, middle - font.getStringWidth(label) / 2, y + 5, TEXT);
        drawLever(middle, y + 23, swing(modern));
        GlStateManager.color(1, 1, 1, 1);
    }

    /** The inventory's own frame: black outline with cut corners, light top, dark bottom. */
    private static void drawPanel(int x, int y) {
        int right = x + WIDTH;
        int bottom = y + HEIGHT;
        Gui.drawRect(x, y, right - 2, y + 1, 0xFF000000);
        Gui.drawRect(x, bottom - 1, right - 2, bottom, 0xFF000000);
        Gui.drawRect(right - 1, y + 2, right, bottom - 2, 0xFF000000);
        Gui.drawRect(right - 2, y + 1, right - 1, y + 2, 0xFF000000);
        Gui.drawRect(right - 2, bottom - 2, right - 1, bottom - 1, 0xFF000000);
        Gui.drawRect(x, y + 1, right - 2, bottom - 1, 0xFFC6C6C6);
        Gui.drawRect(right - 2, y + 2, right - 1, bottom - 2, 0xFFC6C6C6);
        Gui.drawRect(x + OVERLAP, y + 1, right - 3, y + 3, 0xFFFFFFFF);
        Gui.drawRect(x + OVERLAP, bottom - 3, right - 3, bottom - 1, 0xFF555555);
        Gui.drawRect(right - 3, y + 3, right - 1, bottom - 2, 0xFF555555);
    }

    private static float swing(boolean modern) {
        float target = modern ? 1 : -1;
        long now = System.nanoTime();
        float step = (now - lastFrame) / 1000000F / SWING_MILLIS * 2;
        if (Float.isNaN(handle) || step > 2) {
            // Just opened: nothing to swing from.
            handle = target;
        } else {
            handle += Math.max(-step, Math.min(step, target - handle));
        }
        lastFrame = now;
        return handle;
    }

    private static void drawLever(int x, int y, float handle) {
        TextureMap atlas = Minecraft.getMinecraft().getTextureMapBlocks();
        TextureAtlasSprite stone = atlas.getAtlasSprite("minecraft:blocks/cobblestone");
        TextureAtlasSprite lever = atlas.getAtlasSprite("minecraft:blocks/lever");
        Minecraft.getMinecraft().getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);

        // The base, 6 by 8 pixels as on the block, with a dark rim.
        Gui.drawRect(x - 4, y - 5, x + 4, y + 5, 0xFF373737);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        quad(stone, x - 3, y - 4, x + 3, y + 4, 5, 4, 11, 12, 1);

        // The handle, 2 by 10 pixels, and the shadow it throws on the base.
        float tip = y - handle * 9;
        quad(stone, x - 1, y - 1, x + 1, y + 1, 5, 4, 7, 6, 0.45F);
        quad(lever, x - 1, Math.min(y + handle, tip), x + 1, Math.max(y + handle, tip), 7, handle >= 0 ? 6 : 16, 9, handle >= 0 ? 16 : 6, 1);
        GlStateManager.disableBlend();
    }

    /** A part of a sprite, given in sixteenths of it, from the top left corner to the bottom right one. */
    private static void quad(TextureAtlasSprite sprite, float x1, float y1, float x2, float y2,
                             double u1, double v1, double u2, double v2, float brightness) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        vertex(buffer, sprite, x1, y2, u1, v2, brightness);
        vertex(buffer, sprite, x2, y2, u2, v2, brightness);
        vertex(buffer, sprite, x2, y1, u2, v1, brightness);
        vertex(buffer, sprite, x1, y1, u1, v1, brightness);
        tessellator.draw();
    }

    private static void vertex(WorldRenderer buffer, TextureAtlasSprite sprite, float x, float y, double u, double v, float brightness) {
        buffer.pos(x, y, 0).tex(sprite.getInterpolatedU(u), sprite.getInterpolatedV(v))
                .color(brightness, brightness, brightness, 1F).endVertex();
    }

    // Mixin 0.7 does not let one mixin use another's accessor, hence these two.

    /** The items the creative inventory's container lists. */
    public static List<ItemStack> items(Container creative) {
        return ((CreativeContainerAccessor) creative).ionclient$items();
    }

    public static void scrollTo(Container creative, float scroll) {
        ((CreativeContainerAccessor) creative).ionclient$scrollTo(scroll);
    }
}
