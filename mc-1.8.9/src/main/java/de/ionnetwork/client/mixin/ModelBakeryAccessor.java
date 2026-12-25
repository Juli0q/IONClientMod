package de.ionnetwork.client.mixin;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockPart;
import net.minecraft.client.renderer.block.model.BlockPartFace;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.ModelRotation;
import net.minecraft.util.EnumFacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's way from a face of a block model to what is drawn. */
@Mixin(ModelBakery.class)
public interface ModelBakeryAccessor {

    @Invoker("makeBakedQuad")
    BakedQuad ionclient$bakeQuad(BlockPart part, BlockPartFace face, TextureAtlasSprite sprite, EnumFacing side, ModelRotation turn, boolean uvLock);
}
