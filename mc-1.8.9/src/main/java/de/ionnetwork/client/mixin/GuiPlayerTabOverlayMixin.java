package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.chat.IonChatRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiPlayerTabOverlay;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ping Numbers: the tab list shows each player's ping as a number where vanilla draws the bars, in
 * the colour the bars would have had. The bars' place is ten pixels wide, so the number is drawn
 * at half size; at GUI scale 1 that cannot be read, and the bars stay.
 */
@Mixin(GuiPlayerTabOverlay.class)
public abstract class GuiPlayerTabOverlayMixin {

    @Shadow
    @Final
    private Minecraft mc;

    @Unique
    private boolean ionclient$numbers;

    @Inject(method = "renderPlayerlist", at = @At("HEAD"))
    private void ionclient$decide(int width, Scoreboard scoreboard, ScoreObjective objective, CallbackInfo ci) {
        ionclient$numbers = IonSettings.tabPing() && new ScaledResolution(mc).getScaleFactor() >= 2;
    }

    @Inject(method = "drawPing", at = @At("HEAD"), cancellable = true)
    private void ionclient$pingNumber(int width, int x, int y, NetworkPlayerInfo info, CallbackInfo ci) {
        if (!ionclient$numbers) {
            return;
        }
        FontRenderer font = mc.fontRendererObj;
        String text = IonChatRules.pingText(info.getResponseTime());
        GlStateManager.pushMatrix();
        // Above the row like vanilla's bars, right-aligned to where they end.
        GlStateManager.translate(x + width - 1, y + 2, 100.0F);
        GlStateManager.scale(0.5F, 0.5F, 1.0F);
        font.drawStringWithShadow(text, -font.getStringWidth(text), 0, IonChatRules.pingColor(info.getResponseTime()));
        GlStateManager.popMatrix();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        ci.cancel();
    }
}
