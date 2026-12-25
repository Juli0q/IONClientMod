package de.ionnetwork.client.blocks;

import com.google.common.collect.ImmutableMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;

import java.util.Collection;

/**
 * What the chunk renderer gets instead of {@link #standIn} at a position the overlay covers. Asked
 * for a property it answers as the stand-in does, since the only blocks that ask are 1.8 ones
 * looking at their neighbours. Deliberately not one of the game's own state classes: OptiFine keeps
 * tables by block id for those, and this block has no id.
 */
public final class ModernBlockState implements IBlockState {

    final ModernBlock block;
    /** The 1.8 block the world holds here, the one the server sent. */
    public final IBlockState standIn;

    ModernBlockState(ModernBlock block, IBlockState standIn) {
        this.block = block;
        this.standIn = standIn;
    }

    @Override
    public Block getBlock() {
        return block;
    }

    @Override
    public Collection<IProperty> getPropertyNames() {
        return standIn.getPropertyNames();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends Comparable<T>> T getValue(IProperty<T> property) {
        if (standIn.getProperties().containsKey(property)) {
            return standIn.getValue(property);
        }
        // Water next to a waterlogged block asks how high the water stands in it: to the top.
        return property == BlockLiquid.LEVEL ? (T) Integer.valueOf(0) : property.getAllowedValues().iterator().next();
    }

    @Override
    public <T extends Comparable<T>, V extends T> IBlockState withProperty(IProperty<T> property, V value) {
        return this;
    }

    @Override
    public <T extends Comparable<T>> IBlockState cycleProperty(IProperty<T> property) {
        return this;
    }

    @Override
    public ImmutableMap<IProperty, Comparable> getProperties() {
        return standIn.getProperties();
    }

    @Override
    public String toString() {
        return block.name.block + " shown for " + standIn;
    }

    /** The block without its namespace: {@code cherry_planks}. */
    public String blockName() {
        return block.name.block;
    }
}
