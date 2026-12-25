package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernBlockModels;
import de.ionnetwork.client.blocks.ModernBlockState;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.resources.model.IBakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Particles and cracks ask here for the model of a block. */
@Mixin(BlockModelShapes.class)
public abstract class ModernBlocksShapesMixin {

    @Inject(method = "getModelForState", at = @At("HEAD"), cancellable = true)
    private void ionclient$modernModel(IBlockState state, CallbackInfoReturnable<IBakedModel> cir) {
        if (state instanceof ModernBlockState) {
            cir.setReturnValue(ModernBlockModels.of((ModernBlockState) state));
        }
    }

    @Inject(method = "getTexture", at = @At("HEAD"), cancellable = true)
    private void ionclient$modernTexture(IBlockState state, CallbackInfoReturnable<net.minecraft.client.renderer.texture.TextureAtlasSprite> cir) {
        if (state instanceof ModernBlockState) {
            cir.setReturnValue(ModernBlockModels.of((ModernBlockState) state).getParticleTexture());
        }
    }
}
