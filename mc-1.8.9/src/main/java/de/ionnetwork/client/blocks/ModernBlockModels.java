package de.ionnetwork.client.blocks;

import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.BlockPos;
import net.minecraft.world.IBlockAccess;

/** The baked models of modern blocks, for the mixins. */
public final class ModernBlockModels {

    private ModernBlockModels() {
    }

    public static IBakedModel at(ModernBlockState state, IBlockAccess world, BlockPos pos) {
        return state.block.modelAt(world, pos);
    }

    public static IBakedModel of(ModernBlockState state) {
        return state.block.model();
    }

    /** Whether the 1.8 sign at {@code state}'s position only lends it its text. */
    public static boolean isSign(ModernBlockState state) {
        return state.block.isSign();
    }

    public static boolean isHangingSign(ModernBlockState state) {
        return state.block.name.block.endsWith("_hanging_sign");
    }
}
