package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonBlocksProtocol;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shows a modern block from the moment the player places it.
 *
 * <p>The game puts the block into the world itself and hears from the server a moment later. What it
 * puts there is the 1.8 stand-in, so without this the player would see that one until the server
 * names the real block. The same goes for a door the player opens. The guess stands until the server
 * names the block, takes the change back or says nothing for a while.
 */
public final class ModernPlacing {

    /** How far from the clicked block a click changes something: the other half of a bed or a door. */
    private static final int REACH = 2;
    private static final int PATIENCE_TICKS = 100;

    private static final class Guess {
        final String state;
        final IBlockState before;
        int ticks;

        Guess(String state, IBlockState before) {
            this.state = state;
            this.before = before;
        }
    }

    private static final Map<BlockPos, Guess> GUESSES = new HashMap<BlockPos, Guess>();

    /** What was around the clicked block before the click; null outside of one. */
    private static Map<BlockPos, IBlockState> before;
    private static Map<BlockPos, ModernBlockState> shownBefore;

    private ModernPlacing() {
    }

    /** The player is about to right-click a block. */
    public static void beforeClick(WorldClient world, ItemStack held, BlockPos clicked) {
        before = null;
        if (!BlockView.offersItems() || ModernItems.nameOf(held) == null && ModernOverlay.isEmpty()) {
            return;
        }
        before = new HashMap<BlockPos, IBlockState>();
        shownBefore = new HashMap<BlockPos, ModernBlockState>();
        for (BlockPos pos : BlockPos.getAllInBox(clicked.add(-REACH, -REACH, -REACH), clicked.add(REACH, REACH, REACH))) {
            before.put(pos, world.getBlockState(pos));
            ModernBlockState shown = ModernOverlay.at(world, pos);
            if (shown != null) {
                shownBefore.put(pos, shown);
            }
        }
    }

    /** The game has done with the world what it thinks the click does. */
    public static void afterClick(EntityPlayerSP player, WorldClient world, ItemStack held, EnumFacing side) {
        if (before == null) {
            return;
        }
        Map<BlockPos, IBlockState> old = before;
        before = null;
        String item = ModernItems.nameOf(held);
        BlockPos placedAt = null;
        String placed = null;
        for (Map.Entry<BlockPos, IBlockState> entry : old.entrySet()) {
            BlockPos pos = entry.getKey();
            IBlockState now = world.getBlockState(pos);
            if (now == entry.getValue() || now.getBlock().getMaterial() == Material.air) {
                continue;
            }
            if (item != null && !ModernBlocks.assets().isBlock(item) && now.getBlock() != entry.getValue().getBlock()) {
                // The item is no block, only its stand-in is one: raw iron is held as iron ore, a shield as a banner.
                world.invalidateRegionAndSetBlock(pos, entry.getValue());
                continue;
            }
            ModernBlockState shown = shownBefore.get(pos);
            String state = null;
            if (shown != null && shown.standIn.getBlock() == now.getBlock()) {
                state = PlacedState.changed(shown.block.name, properties(world, pos, now));
            } else if (item != null && held.getItem() != null) {
                boolean inWater = entry.getValue().getBlock().getMaterial() == Material.water
                        && entry.getValue().getValue(BlockLiquid.LEVEL) == 0;
                state = PlacedState.placed(item, properties(world, pos, now), side.getName(), player.getHorizontalFacing().getName(),
                        BlockPistonBase.getFacingFromEntity(world, pos, player).getName(), inWater);
                if (placedAt == null || pos.getY() < placedAt.getY()) {
                    // A door is two blocks but one sound, at the lower one.
                    placedAt = pos;
                    placed = state;
                }
            }
            if (state != null) {
                GUESSES.put(pos, new Guess(state, entry.getValue()));
                show(world, pos, state);
            }
        }
        if (placed != null) {
            ModernSounds.placed(placedAt, new ModernStateName(placed).block);
        }
    }

    /** The server set a block. Its name, if it has one, comes in the next message. */
    public static void serverSet(World world, BlockPos pos, IBlockState state) {
        Guess guess = GUESSES.isEmpty() ? null : GUESSES.get(pos);
        if (guess == null) {
            return;
        }
        if (state == guess.before || state.getBlock().getMaterial() == Material.air) {
            GUESSES.remove(pos);
            show(world, pos, null);
        } else {
            // It may stand a little differently than the game thought.
            show(world, pos, guess.state);
        }
    }

    /** The server named the blocks at these positions. */
    static void named(int chunkX, int chunkZ, IonBlocksProtocol.Section section) {
        for (int i = 0; i < section.positions.length && !GUESSES.isEmpty(); i++) {
            int position = section.positions[i];
            GUESSES.remove(new BlockPos(chunkX << 4 | position & 15, section.y << 4 | position >> 8, chunkZ << 4 | position >> 4 & 15));
        }
    }

    public static void tick(World world) {
        for (Iterator<Map.Entry<BlockPos, Guess>> guesses = GUESSES.entrySet().iterator(); guesses.hasNext(); ) {
            Map.Entry<BlockPos, Guess> guess = guesses.next();
            if (++guess.getValue().ticks > PATIENCE_TICKS) {
                guesses.remove();
                show(world, guess.getKey(), null);
            }
        }
    }

    static void clear() {
        GUESSES.clear();
        before = null;
    }

    private static void show(World world, BlockPos pos, String state) {
        if (!TallWorld.outsideVanilla(pos.getY()) || TallWorld.contains(pos.getY())) {
            short position = (short) ((pos.getY() & 15) << 8 | (pos.getZ() & 15) << 4 | pos.getX() & 15);
            ModernOverlay.update(world, pos.getX() >> 4, pos.getZ() >> 4,
                    new IonBlocksProtocol.Section(pos.getY() >> 4, new short[]{position}, new String[]{state}));
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Map<String, String> properties(World world, BlockPos pos, IBlockState state) {
        Block block = state.getBlock();
        Map<String, String> properties = new LinkedHashMap<String, String>();
        for (Map.Entry<IProperty, Comparable> property : block.getActualState(state, world, pos).getProperties().entrySet()) {
            properties.put(property.getKey().getName(), property.getKey().getName(property.getValue()));
        }
        if (block instanceof BlockSlab && ((BlockSlab) block).isDouble()) {
            properties.remove("half");
            properties.put("type", "double");
        }
        return properties;
    }
}
