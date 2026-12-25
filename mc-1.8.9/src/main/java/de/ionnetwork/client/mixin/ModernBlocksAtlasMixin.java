package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernBlocks;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts the modern block textures on the block atlas, the one whose base path is {@code textures}. */
@Mixin(TextureMap.class)
public abstract class ModernBlocksAtlasMixin {

    @Shadow
    @Final
    private String basePath;

    @Inject(method = "loadTextureAtlas", at = @At("HEAD"))
    private void ionclient$registerModernBlocks(IResourceManager resources, CallbackInfo ci) {
        if ("textures".equals(basePath)) {
            ModernBlocks.registerSprites((TextureMap) (Object) this);
        }
    }

    @Inject(method = "loadTextureAtlas", at = @At("TAIL"))
    private void ionclient$modernBlocksStitched(IResourceManager resources, CallbackInfo ci) {
        if ("textures".equals(basePath)) {
            ModernBlocks.stitched((TextureMap) (Object) this);
        }
    }
}
