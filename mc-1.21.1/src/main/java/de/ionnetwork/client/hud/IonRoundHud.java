package de.ionnetwork.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** {@link RoundOverlay} on 1.21.1; {@code GuiHudMixin} calls it where the game draws the same part. */
public final class IonRoundHud {

    private record Painter(GuiGraphics graphics) implements RoundOverlay.Painter {
        @Override
        public void fill(int left, int top, int right, int bottom, int color) {
            graphics.fill(left, top, right, bottom, color);
        }

        @Override
        public void text(String text, int x, int y, int color, boolean shadow) {
            graphics.drawString(Minecraft.getInstance().font, text, x, y, color, shadow);
        }

        @Override
        public int textWidth(String text) {
            return Minecraft.getInstance().font.width(text);
        }
    }

    private IonRoundHud() {
    }

    public static void drawCrosshair(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        RoundOverlay.drawCrosshair(new Painter(graphics), graphics.guiWidth(), graphics.guiHeight(), mc.player.getYRot(),
                System.currentTimeMillis());
    }

    public static void drawExperience(GuiGraphics graphics) {
        RoundOverlay.drawExperience(new Painter(graphics), graphics.guiWidth(), graphics.guiHeight(), System.currentTimeMillis());
    }

    public static void drawLevel(GuiGraphics graphics) {
        RoundOverlay.drawLevel(new Painter(graphics), graphics.guiWidth(), graphics.guiHeight());
    }
}
