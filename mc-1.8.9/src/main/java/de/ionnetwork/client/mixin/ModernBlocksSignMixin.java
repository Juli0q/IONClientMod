package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernBlockModels;
import de.ionnetwork.client.blocks.ModernBlockState;
import de.ionnetwork.client.blocks.ModernOverlay;
import net.minecraft.client.model.ModelSign;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.tileentity.TileEntitySignRenderer;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntitySign;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Where a modern sign is shown, the 1.8 sign standing in for it only writes the text on it. */
@Mixin(TileEntitySignRenderer.class)
public abstract class ModernBlocksSignMixin {

    @Unique
    private static final String RENDER = "renderTileEntityAt(Lnet/minecraft/tileentity/TileEntitySign;DDDFI)V";

    @Unique
    private ModernBlockState ionclient$shown;

    @Inject(method = RENDER, at = @At("HEAD"))
    private void ionclient$findModernSign(TileEntitySign sign, double x, double y, double z, float partialTicks, int damage, CallbackInfo ci) {
        ModernBlockState shown = ModernOverlay.at(sign.getWorld(), sign.getPos());
        ionclient$shown = shown != null && ModernBlockModels.isSign(shown) ? shown : null;
    }

    @Redirect(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/ModelSign;renderSign()V"))
    private void ionclient$onlyText(ModelSign model) {
        if (ionclient$shown == null) {
            model.renderSign();
        }
    }

    /** A hanging sign's board is lower than the stand-in's, and always in the middle of the block. */
    @Inject(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/tileentity/TileEntitySignRenderer;getFontRenderer()Lnet/minecraft/client/gui/FontRenderer;"))
    private void ionclient$onTheBoard(TileEntitySign sign, double x, double y, double z, float partialTicks, int damage, CallbackInfo ci) {
        if (ionclient$shown != null && ModernBlockModels.isHangingSign(ionclient$shown)) {
            boolean onWall = sign.getBlockType() == Blocks.wall_sign;
            GlStateManager.translate(0, onWall ? -0.208F : -0.521F, onWall ? 0.4625F : 0.025F);
        }
    }
}
