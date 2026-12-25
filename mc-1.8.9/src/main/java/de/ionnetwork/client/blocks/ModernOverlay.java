package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonBlocksProtocol;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.util.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Where the world's modern blocks are.
 *
 * <p>The client world itself holds what the server sent, the 1.8 stand-ins. An entry here remembers
 * the stand-in it was announced over and only counts while the world still holds that, so a block
 * the player just broke or replaced shows at once, before the server confirms it.
 *
 * <p>Written on the client thread, read by the chunk workers: sections are replaced, never changed.
 */
public final class ModernOverlay {

    /** The lowest section there can be, and how many from there up; the ones around 1.8's own are {@link TallWorld}'s. */
    private static final int LOWEST = IonBlocksProtocol.TALL_MIN_SECTION;
    private static final int SECTIONS = IonBlocksProtocol.TALL_MAX_SECTION - LOWEST;
    private static final int SECTION_SIZE = 4096;

    /** One section's modern blocks: {@code cells} holds 1 + the index into {@code states}, or 0. */
    private static final class Section {
        final ModernBlockState[] states;
        final char[] cells;

        Section(ModernBlockState[] states, char[] cells) {
            this.states = states;
            this.cells = cells;
        }
    }

    private static final Map<Long, AtomicReferenceArray<Section>> CHUNKS =
            new ConcurrentHashMap<Long, AtomicReferenceArray<Section>>();

    /** Whether the player sees the modern blocks at the moment; see {@link BlockView}. */
    private static volatile boolean shown;

    private ModernOverlay() {
    }

    // Reading

    /** What to draw at a position where the world holds {@code raw}. */
    public static IBlockState swap(IBlockState raw, int x, int y, int z) {
        if (!shown || CHUNKS.isEmpty() || y < LOWEST << 4 || y >= LOWEST + SECTIONS << 4) {
            return raw;
        }
        AtomicReferenceArray<Section> chunk = CHUNKS.get(key(x >> 4, z >> 4));
        Section section = chunk == null ? null : chunk.get((y >> 4) - LOWEST);
        if (section == null) {
            return raw;
        }
        int cell = section.cells[(y & 15) << 8 | (z & 15) << 4 | x & 15];
        if (cell == 0) {
            return raw;
        }
        ModernBlockState state = section.states[cell - 1];
        return state.standIn == raw ? state : raw;
    }

    /** The modern block shown at {@code pos} of the client's world, or null. */
    public static ModernBlockState at(World world, BlockPos pos) {
        if (!shown || world != Minecraft.getMinecraft().theWorld) {
            return null;
        }
        IBlockState state = swap(world.getBlockState(pos), pos.getX(), pos.getY(), pos.getZ());
        return state instanceof ModernBlockState ? (ModernBlockState) state : null;
    }

    /** Whether no modern block is shown anywhere. */
    public static boolean isEmpty() {
        return !shown || CHUNKS.isEmpty();
    }

    static int sectionCount() {
        int count = 0;
        for (AtomicReferenceArray<Section> chunk : CHUNKS.values()) {
            for (int y = 0; y < SECTIONS; y++) {
                count += chunk.get(y) == null ? 0 : 1;
            }
        }
        return count;
    }

    // Writing, on the client thread

    static void replaceChunk(World world, int chunkX, int chunkZ, List<IonBlocksProtocol.Section> sections) {
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        if (chunk.isEmpty()) {
            // Not here yet. The world answers with a chunk at 0, 0 then; the names come again with the real one.
            return;
        }
        AtomicReferenceArray<Section> before = CHUNKS.remove(key(chunkX, chunkZ));
        for (int y = 0; before != null && y < SECTIONS; y++) {
            if (before.get(y) != null) {
                redraw(world, chunkX, y + LOWEST, chunkZ);
            }
        }
        for (IonBlocksProtocol.Section section : sections) {
            apply(world, chunk, section, true);
        }
    }

    static void update(World world, int chunkX, int chunkZ, IonBlocksProtocol.Section section) {
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        if (!chunk.isEmpty()) {
            apply(world, chunk, section, section.positions.length > 1);
        }
    }

    private static void apply(World world, Chunk chunk, IonBlocksProtocol.Section update, boolean wholeSection) {
        long key = key(chunk.xPosition, chunk.zPosition);
        AtomicReferenceArray<Section> sections = CHUNKS.get(key);
        Section before = sections == null ? null : sections.get(update.y - LOWEST);
        List<ModernBlockState> states = new ArrayList<ModernBlockState>();
        char[] cells = new char[SECTION_SIZE];
        if (before != null) {
            states.addAll(Arrays.asList(before.states));
            System.arraycopy(before.cells, 0, cells, 0, cells.length);
        }
        // A block can stand in for several modern ones and the other way round, so a cell is a pair.
        Map<ModernBlock, Map<IBlockState, Integer>> index = new IdentityHashMap<ModernBlock, Map<IBlockState, Integer>>();
        for (int i = 0; i < states.size(); i++) {
            remember(index, states.get(i), i + 1);
        }
        for (int i = 0; i < update.positions.length; i++) {
            int position = update.positions[i];
            ModernBlock block = update.states[i] == null ? null : ModernBlocks.block(update.states[i]);
            if (block == null) {
                cells[position] = 0;
                continue;
            }
            IBlockState standIn = chunk.getBlockState(new BlockPos(position & 15, update.y << 4 | position >> 8, position >> 4 & 15));
            Map<IBlockState, Integer> byStandIn = index.get(block);
            Integer cell = byStandIn == null ? null : byStandIn.get(standIn);
            if (cell == null) {
                ModernBlockState state = new ModernBlockState(block, standIn);
                states.add(state);
                cell = states.size();
                remember(index, state, cell);
            }
            cells[position] = (char) cell.intValue();
        }
        Section after = compact(states, cells);
        if (sections == null) {
            if (after == null) {
                return;
            }
            sections = new AtomicReferenceArray<Section>(SECTIONS);
            CHUNKS.put(key, sections);
        }
        sections.set(update.y - LOWEST, after);
        if (wholeSection) {
            redraw(world, chunk.xPosition, update.y, chunk.zPosition);
        } else if (shown && update.positions.length == 1) {
            int position = update.positions[0];
            world.markBlockForUpdate(new BlockPos(chunk.xPosition << 4 | position & 15, update.y << 4 | position >> 8,
                    chunk.zPosition << 4 | position >> 4 & 15));
        }
    }

    private static void remember(Map<ModernBlock, Map<IBlockState, Integer>> index, ModernBlockState state, int cell) {
        Map<IBlockState, Integer> byStandIn = index.get(state.block);
        if (byStandIn == null) {
            byStandIn = new IdentityHashMap<IBlockState, Integer>();
            index.put(state.block, byStandIn);
        }
        byStandIn.put(state.standIn, cell);
    }

    /** Drops states no cell uses any more, so a section edited all day does not grow. */
    private static Section compact(List<ModernBlockState> states, char[] cells) {
        char[] renamed = new char[states.size() + 1];
        List<ModernBlockState> used = new ArrayList<ModernBlockState>();
        for (int i = 0; i < cells.length; i++) {
            int cell = cells[i];
            if (cell != 0) {
                if (renamed[cell] == 0) {
                    used.add(states.get(cell - 1));
                    renamed[cell] = (char) used.size();
                }
                cells[i] = renamed[cell];
            }
        }
        return used.isEmpty() ? null : new Section(used.toArray(new ModernBlockState[0]), cells);
    }

    /** Forgets a chunk that was unloaded or is about to be filled again. */
    public static void forgetChunk(int chunkX, int chunkZ) {
        CHUNKS.remove(key(chunkX, chunkZ));
    }

    /** Forgets everything: another world. */
    public static void clear() {
        CHUNKS.clear();
    }

    static void show(boolean modern) {
        if (shown == modern) {
            return;
        }
        shown = modern;
        World world = Minecraft.getMinecraft().theWorld;
        if (world == null) {
            return;
        }
        for (Map.Entry<Long, AtomicReferenceArray<Section>> chunk : CHUNKS.entrySet()) {
            for (int y = 0; y < SECTIONS; y++) {
                if (chunk.getValue().get(y) != null) {
                    redraw(world, (int) (chunk.getKey() >> 32), y + LOWEST, (int) (long) chunk.getKey());
                }
            }
        }
    }

    /** Has the section drawn again, and the edges of its neighbours, whose faces it may hide. */
    private static void redraw(World world, int chunkX, int sectionY, int chunkZ) {
        int x = chunkX << 4;
        int y = sectionY << 4;
        int z = chunkZ << 4;
        world.markBlockRangeForRenderUpdate(x - 1, y - 1, z - 1, x + 16, y + 16, z + 16);
    }

    private static Long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }
}
