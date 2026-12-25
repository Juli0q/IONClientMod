package de.ionnetwork.client.mixin;

import com.mojang.authlib.GameProfile;
import de.ionnetwork.client.capes.CapeTextures;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gives players the cape they wear at OptiFine, LabyMod or MinecraftCapes, over their Minecraft one.
 *
 * <p>Only the cape layer asks for this texture, so only players that are actually drawn are looked
 * up, not everyone in the tab list. With OptiFine installed the question only gets here for players
 * without an OptiFine cape, and not at all when its "Show Capes" is off.
 */
@Mixin(NetworkPlayerInfo.class)
public abstract class NetworkPlayerInfoMixin {

    @Shadow
    @Final
    private GameProfile gameProfile;

    @Inject(method = "getLocationCape", at = @At("HEAD"), cancellable = true)
    private void ionclient$wearServiceCape(CallbackInfoReturnable<ResourceLocation> cir) {
        ResourceLocation cape = CapeTextures.of(gameProfile);
        if (cape != null) {
            cir.setReturnValue(cape);
        }
    }
}
