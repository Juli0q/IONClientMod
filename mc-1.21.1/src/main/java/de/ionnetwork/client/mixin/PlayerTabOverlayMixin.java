package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.chat.IonChatRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ping Numbers: the tab list shows each player's ping as a number where vanilla draws the bars, in
 * the colour the bars would have had. The bars' place is ten pixels wide, so the number is drawn
 * at half size; at GUI scale 1 that cannot be read, and the bars stay.
 */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)
    private void ionclient$pingNumber(GuiGraphics graphics, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
        if (!IonSettings.tabPing() || minecraft.getWindow().getGuiScale() < 2.0) {
            return;
        }
        Font font = minecraft.font;
        String text = IonChatRules.pingText(info.getLatency());
        graphics.pose().pushPose();
        // Above the row like vanilla's bars, right-aligned to where they end.
        graphics.pose().translate(x + width - 1, y + 2, 100.0F);
        graphics.pose().scale(0.5F, 0.5F, 1.0F);
        graphics.drawString(font, text, -font.width(text), 0, IonChatRules.pingColor(info.getLatency()), true);
        graphics.pose().popPose();
        ci.cancel();
    }
}
