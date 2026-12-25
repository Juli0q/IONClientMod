package de.ionnetwork.client.blocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;

/**
 * The world without the overlay, for 1.8 blocks that shape themselves after their neighbours. A
 * fence asks whether the block beside it is a fence; it has to see the 1.8 fence standing in for a
 * cherry one, not a block it has never heard of.
 */
public final class PlainView implements IBlockAccess {

    private final IBlockAccess world;

    private PlainView(IBlockAccess world) {
        this.world = world;
    }

    public static IBlockAccess of(IBlockAccess world) {
        return new PlainView(world);
    }

    @Override
    public IBlockState getBlockState(BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return state instanceof ModernBlockState ? ((ModernBlockState) state).standIn : state;
    }

    @Override
    public TileEntity getTileEntity(BlockPos pos) {
        return world.getTileEntity(pos);
    }

    @Override
    public int getCombinedLight(BlockPos pos, int lightValue) {
        return world.getCombinedLight(pos, lightValue);
    }

    @Override
    public boolean isAirBlock(BlockPos pos) {
        return world.isAirBlock(pos);
    }

    @Override
    public BiomeGenBase getBiomeGenForCoords(BlockPos pos) {
        return world.getBiomeGenForCoords(pos);
    }

    @Override
    public boolean extendedLevelsInChunkCache() {
        return world.extendedLevelsInChunkCache();
    }

    @Override
    public int getStrongPower(BlockPos pos, EnumFacing direction) {
        return world.getStrongPower(pos, direction);
    }

    @Override
    public WorldType getWorldType() {
        return world.getWorldType();
    }

    /** Forge adds this one to the interface. */
    public boolean isSideSolid(BlockPos pos, EnumFacing side, boolean fallback) {
        return getBlockState(pos).getBlock().isBlockSolid(this, pos, side);
    }
}
