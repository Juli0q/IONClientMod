package de.ionnetwork.client.blocks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.ColorizerFoliage;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeColorHelper;

import java.util.List;

/**
 * One modern block state as something the chunk renderer can draw. It only ever exists inside the
 * renderer: it is not registered, has no id, and the world never holds it (see
 * {@link ModernOverlay}), so it answers the questions rendering asks and nothing else.
 */
public final class ModernBlock extends Block {

    final ModernStateName name;
    final List<List<ModernAssets.Choice>> parts;
    final boolean inWater;
    private final EnumWorldBlockLayer layer;
    private final boolean opaque;
    private final boolean whole;
    private final boolean joinsItself;
    private final ModernTint tint;
    private final EnumOffsetType offset;
    private volatile ModernBaker.Baked baked;

    ModernBlock(ModernStateName name, List<List<ModernAssets.Choice>> parts, ModernAssets assets) {
        super(name.inWater() ? Material.water : Material.rock);
        this.name = name;
        this.parts = parts;
        this.inWater = name.inWater();
        int alpha = ModernAssets.OPAQUE;
        boolean whole = false;
        for (List<ModernAssets.Choice> part : parts) {
            for (ModernAssets.Choice choice : part) {
                ModernAssets.Model model = assets.model(choice.model);
                if (model == null) {
                    continue;
                }
                for (ModernAssets.Element element : model.elements) {
                    boolean closed = element.isWholeBlock();
                    for (ModernAssets.Face face : element.faces) {
                        closed &= face != null;
                        if (face != null) {
                            alpha = Math.max(alpha, face.blended ? ModernAssets.BLENDED : assets.alpha(face.texture));
                        }
                    }
                    whole |= closed;
                }
            }
        }
        this.whole = whole;
        this.opaque = whole && alpha == ModernAssets.OPAQUE;
        this.layer = alpha == ModernAssets.OPAQUE ? EnumWorldBlockLayer.SOLID
                : alpha == ModernAssets.BLENDED ? EnumWorldBlockLayer.TRANSLUCENT
                : whole ? EnumWorldBlockLayer.CUTOUT_MIPPED : EnumWorldBlockLayer.CUTOUT;
        this.joinsItself = whole && !opaque && !name.block.endsWith("_leaves") && !name.block.equals("mangrove_roots");
        this.tint = ModernTint.of(name);
        // The water around a plant is drawn with it and has to stay put.
        this.offset = inWater ? EnumOffsetType.NONE : ModernTint.offsetOf(name.block);
        this.fullBlock = opaque;
        this.translucent = !opaque;
        this.useNeighborBrightness = !opaque;
        setLightOpacity(opaque ? 255 : 0);
    }

    /** The model for the layer being drawn, picked by position where the block has several. */
    IBakedModel modelAt(IBlockAccess world, BlockPos pos) {
        boolean water = inWater && DrawnLayer.get() == EnumWorldBlockLayer.TRANSLUCENT;
        ModernBaker.Baked models = baked();
        if (!water) {
            return models.at(pos);
        }
        boolean covered = world.getBlockState(pos.up()).getBlock().getMaterial() == Material.water;
        return models.inWater(layer == EnumWorldBlockLayer.TRANSLUCENT ? models.at(pos) : null, covered);
    }

    /** The model without a position, for particles and the cracks of a block being broken. */
    IBakedModel model() {
        return baked().first();
    }

    private ModernBaker.Baked baked() {
        ModernBaker.Baked current = baked;
        if (current == null || current.generation != ModernBlocks.generation()) {
            // Two chunk workers may bake it at once; both get the same result.
            current = ModernBaker.bake(this);
            baked = current;
        }
        return current;
    }

    // What the renderer asks

    /** Forge's per-layer question; plain Minecraft asks {@link #getBlockLayer}. */
    public boolean canRenderInLayer(EnumWorldBlockLayer asked) {
        DrawnLayer.asked(asked);
        return asked == layer || inWater && asked == EnumWorldBlockLayer.TRANSLUCENT;
    }

    @Override
    public EnumWorldBlockLayer getBlockLayer() {
        DrawnLayer.asked(layer);
        return layer;
    }

    @Override
    public int getRenderType() {
        return 3;
    }

    @Override
    public boolean isOpaqueCube() {
        return opaque;
    }

    @Override
    public boolean isFullCube() {
        return whole;
    }

    @Override
    public boolean shouldSideBeRendered(IBlockAccess world, BlockPos neighbour, EnumFacing side) {
        Block other = world.getBlockState(neighbour).getBlock();
        if (inWater && DrawnLayer.get() == EnumWorldBlockLayer.TRANSLUCENT && other.getMaterial() == Material.water) {
            return false;
        }
        if (other instanceof ModernBlock && ((ModernBlock) other).name.block.equals(name.block)
                && (joinsItself || name.block.equals("mangrove_roots") && side.getAxis() == EnumFacing.Axis.Y)) {
            return false;
        }
        return !other.isOpaqueCube();
    }

    @Override
    public int colorMultiplier(IBlockAccess world, BlockPos pos, int index) {
        return index == ModernBaker.WATER_TINT ? BiomeColorHelper.getWaterColorAtPos(world, pos) : tint.at(world, pos);
    }

    @Override
    public int getRenderColor(IBlockState state) {
        return tint == ModernTint.FOLIAGE ? ColorizerFoliage.getFoliageColorBasic() : tint.plain;
    }

    @Override
    public EnumOffsetType getOffsetType() {
        return offset;
    }

    /**
     * The stand-in's: a 1.8 door asks its other half for this, whatever is shown there. The two
     * differ while a door swings, since only one half changes and loses its name.
     */
    @Override
    public int getMetaFromState(IBlockState state) {
        if (state instanceof ModernBlockState) {
            IBlockState standIn = ((ModernBlockState) state).standIn;
            return standIn.getBlock().getMetaFromState(standIn);
        }
        return super.getMetaFromState(state);
    }

    // Signs: their text is still drawn by the 1.8 sign that stands in for them.

    public boolean hasTileEntity(IBlockState state) {
        return isSign();
    }

    @Override
    public boolean hasTileEntity() {
        return isSign();
    }

    boolean isSign() {
        return name.block.endsWith("_sign");
    }
}
