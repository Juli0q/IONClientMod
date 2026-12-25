package de.ionnetwork.client.mixin;

import de.ionnetwork.client.capes.CapeTextures;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives players the cape they wear at OptiFine, LabyMod or MinecraftCapes, over their Minecraft one.
 *
 * <p>Hooked on the player in the world rather than on its tab-list entry, whose skin the tab list
 * and the social screen ask for as well: only players that are actually drawn are looked up.
 */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void ionclient$wearServiceCape(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin dressed = CapeTextures.dress((AbstractClientPlayer) (Object) this, cir.getReturnValue());
        if (dressed != null) {
            cir.setReturnValue(dressed);
        }
    }
}
