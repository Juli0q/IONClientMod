package de.ionnetwork.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.world.storage.WorldInfo;

/**
 * {@link RoundOverlay} on 1.8.9. The game's own bar and hearts stay the game's to draw; what they
 * read is changed for just that moment ({@link #beforeExperience}, {@link #beforeHearts}).
 */
public final class IonRoundHud {

    private static final RoundOverlay.Painter PAINTER = new RoundOverlay.Painter() {
        @Override
        public void fill(int left, int top, int right, int bottom, int color) {
            Gui.drawRect(left, top, right, bottom, color);
        }

        @Override
        public void text(String text, int x, int y, int color, boolean shadow) {
            // drawRect leaves blending off, and a fading text needs it.
            GlStateManager.enableBlend();
            Minecraft.getMinecraft().fontRendererObj.drawString(text, x, y, color, shadow);
        }

        @Override
        public int textWidth(String text) {
            return Minecraft.getMinecraft().fontRendererObj.getStringWidth(text);
        }
    };

    private static boolean levelHidden;
    private static int hiddenLevel;
    private static WorldInfo hardcoreWorld;

    private IonRoundHud() {
    }

    /** Over the whole HUD: what is drawn around the crosshair. */
    public static void drawCrosshair(int width, int height) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            return;
        }
        begin();
        RoundOverlay.drawCrosshair(PAINTER, width, height, mc.thePlayer.rotationYaw, System.currentTimeMillis());
        end();
    }

    /** The game leaves the level out at 0, which makes room for the kit items. */
    public static void beforeExperience() {
        Minecraft mc = Minecraft.getMinecraft();
        if (!levelHidden && mc.thePlayer != null && RoundOverlay.level() != null) {
            levelHidden = true;
            hiddenLevel = mc.thePlayer.experienceLevel;
            mc.thePlayer.experienceLevel = 0;
        }
    }

    public static void afterExperience(int width, int height) {
        restore();
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || !mc.playerController.gameIsSurvivalOrAdventure()) {
            return;
        }
        begin();
        RoundOverlay.drawExperience(PAINTER, width, height, System.currentTimeMillis());
        RoundOverlay.drawLevel(PAINTER, width, height);
        end();
    }

    /** The game draws hardcore's hearts in a hardcore world. */
    public static void beforeHearts() {
        Minecraft mc = Minecraft.getMinecraft();
        if (hardcoreWorld == null && mc.theWorld != null && RoundOverlay.flawlessHearts()
                && !mc.theWorld.getWorldInfo().isHardcoreModeEnabled()) {
            hardcoreWorld = mc.theWorld.getWorldInfo();
            hardcoreWorld.setHardcore(true);
        }
    }

    /**
     * Puts back what the two {@code before} methods changed. Called right after the part was drawn, and
     * every tick, in case another mod kept the game from drawing it.
     */
    public static void restore() {
        if (levelHidden) {
            levelHidden = false;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null) {
                mc.thePlayer.experienceLevel = hiddenLevel;
            }
        }
        if (hardcoreWorld != null) {
            hardcoreWorld.setHardcore(false);
            hardcoreWorld = null;
        }
    }

    /** Without the alpha test, which would swallow everything fainter than a tenth. */
    private static void begin() {
        GlStateManager.disableAlpha();
    }

    private static void end() {
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
