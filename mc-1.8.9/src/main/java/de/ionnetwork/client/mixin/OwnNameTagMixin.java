package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Own Name Tag: vanilla draws a name tag for everyone but the player the view belongs to. In third
 * person that check is given nobody to leave out. The player drawn in the inventory is told apart
 * by its shadow, which that screen turns off, and keeps no tag.
 */
@Mixin(RendererLivingEntity.class)
public abstract class OwnNameTagMixin {

    @Redirect(method = "canRenderName(Lnet/minecraft/entity/EntityLivingBase;)Z",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/entity/RenderManager;livingPlayer:Lnet/minecraft/entity/Entity;"))
    private Entity ionclient$ownNameTag(RenderManager manager) {
        boolean show = IonVisuals.ownNameTag() && Minecraft.getMinecraft().gameSettings.thirdPersonView != 0
                && manager.isRenderShadow();
        return show ? null : manager.livingPlayer;
    }
}
