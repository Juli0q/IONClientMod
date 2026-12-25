package de.ionnetwork.client.mixin;

import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Own Name Tag: vanilla draws a name tag for everyone but the entity the camera belongs to. In
 * third person that check is given nobody to leave out. The player drawn in the inventory is told
 * apart by its shadow, which that screen turns off, and keeps no tag.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class OwnNameTagMixin {

    @Redirect(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"), require = 0)
    private Entity ionclient$ownNameTag(Minecraft minecraft) {
        boolean show = IonVisuals.ownNameTag() && !minecraft.options.getCameraType().isFirstPerson()
                && ((EntityRenderDispatcherAccessor) minecraft.getEntityRenderDispatcher()).ionclient$rendersShadow();
        return show ? null : minecraft.getCameraEntity();
    }
}
