package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonSteamKeyboard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Closes Steam's on-screen keyboard with the screen it was opened for (see {@link IonSteamKeyboard}). */
@Mixin(Minecraft.class)
public abstract class MinecraftScreenMixin {

    @Inject(method = "displayGuiScreen", at = @At("HEAD"))
    private void ionclient$closeSteamKeyboard(GuiScreen screen, CallbackInfo ci) {
        IonSteamKeyboard.screenChanged();
    }

    // TEMPORARY: F3 does not open the debug screen for one user; see what the game makes of the key.
    @Inject(method = "dispatchKeypresses", at = @At("HEAD"), require = 0)
    private void ionclient$traceF3(CallbackInfo ci) {
        if (org.lwjgl.input.Keyboard.getEventKey() == 61) {
            Minecraft mc = (Minecraft) (Object) this;
            System.out.println("[ionclient/f3] game event state=" + org.lwjgl.input.Keyboard.getEventKeyState()
                    + " screen=" + (mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getName())
                    + " showDebugInfo=" + mc.gameSettings.showDebugInfo + " hideGUI=" + mc.gameSettings.hideGUI);
        }
    }
}
