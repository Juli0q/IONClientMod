package de.ionnetwork.client.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Own Name Tag tells the player drawn in the inventory, which has no shadow, from the one in the world. */
@Mixin(EntityRenderDispatcher.class)
public interface EntityRenderDispatcherAccessor {

    @Accessor("shouldRenderShadow")
    boolean ionclient$rendersShadow();
}
