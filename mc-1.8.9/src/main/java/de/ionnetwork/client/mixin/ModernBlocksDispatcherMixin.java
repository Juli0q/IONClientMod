package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernBlockModels;
import de.ionnetwork.client.blocks.ModernBlockState;
import de.ionnetwork.client.blocks.ModernOverlay;
import de.ionnetwork.client.blocks.PlainView;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Models for modern blocks, and 1.8 blocks joining up with them as they do with their stand-ins. */
@Mixin(BlockRendererDispatcher.class)
public abstract class ModernBlocksDispatcherMixin {

    @Inject(method = "getModelFromBlockState", at = @At("HEAD"), cancellable = true)
    private void ionclient$modernModel(IBlockState state, IBlockAccess world, BlockPos pos, CallbackInfoReturnable<IBakedModel> cir) {
        if (state instanceof ModernBlockState) {
            cir.setReturnValue(ModernBlockModels.at((ModernBlockState) state, world, pos));
        }
    }

    @Redirect(method = "getModelFromBlockState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/block/Block;getActualState(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/util/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState ionclient$joinStandIns(Block block, IBlockState state, IBlockAccess world, BlockPos pos) {
        return block.getActualState(state, ModernOverlay.isEmpty() ? world : PlainView.of(world), pos);
    }

    /** The cracks of a block being broken have the shape of what is seen. */
    @Inject(method = "renderBlockDamage", at = @At("HEAD"), cancellable = true)
    private void ionclient$modernDamage(IBlockState state, BlockPos pos, TextureAtlasSprite sprite, IBlockAccess world, CallbackInfo ci) {
        ModernBlockState shown = state instanceof ModernBlockState ? null : ModernOverlay.at(Minecraft.getMinecraft().theWorld, pos);
        if (shown != null) {
            renderBlockDamage(shown, pos, sprite, world);
            ci.cancel();
        }
    }

    @Shadow
    public abstract void renderBlockDamage(IBlockState state, BlockPos pos, TextureAtlasSprite sprite, IBlockAccess world);
}
