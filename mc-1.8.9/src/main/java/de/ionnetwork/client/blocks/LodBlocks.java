package de.ionnetwork.client.blocks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.world.World;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Modern blocks for our 1.8.9 port of Distant Horizons, which finds this class by its name and calls every
 * method here. A state it gets is the same object each time for the same block over the same stand-in, so
 * it can be a key. Everything but {@link #onChunkNamed} may be called on any thread.
 */
public final class LodBlocks {

    /** Told the x and z of a chunk whose modern blocks just became known, on the client thread. */
    public interface ChunkListener {
        void named(int chunkX, int chunkZ);
    }

    private static final class Key {
        final String name;
        final IBlockState standIn;

        Key(String name, IBlockState standIn) {
            this.name = name;
            this.standIn = standIn;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key && ((Key) other).standIn == standIn && ((Key) other).name.equals(name);
        }

        @Override
        public int hashCode() {
            return name.hashCode() * 31 + System.identityHashCode(standIn);
        }
    }

    private static final Map<Key, ModernBlockState> STATES = new ConcurrentHashMap<Key, ModernBlockState>();
    private static volatile ChunkListener listener;

    private LodBlocks() {
    }

    /** Whether the blocks can be drawn yet. Until then {@link #state} knows none. */
    public static boolean ready() {
        return ModernBlocks.ready();
    }

    /** Whether the player sees modern blocks as themselves. */
    public static boolean shown() {
        return BlockView.shown();
    }

    /**
     * The block called {@code name} ({@code minecraft:cherry_log[axis=x]}) where 1.8 has {@code standIn}, or null
     * when it cannot be drawn.
     */
    public static IBlockState state(String name, IBlockState standIn) {
        ModernBlock block = ready() ? ModernBlocks.block(name) : null;
        return block == null ? null : shared(block, standIn);
    }

    /** What is seen at a position of {@code world} that holds {@code raw}: a modern block, or {@code raw} itself. */
    public static IBlockState at(World world, IBlockState raw, int x, int y, int z) {
        if (world != Minecraft.getMinecraft().theWorld) {
            return raw;
        }
        IBlockState seen = ModernOverlay.swap(raw, x, y, z);
        return seen == raw ? raw : shared(((ModernBlockState) seen).block, raw);
    }

    /** The full name of a modern block, or null for a block of 1.8. */
    public static String name(IBlockState state) {
        return state instanceof ModernBlockState ? ((ModernBlockState) state).block.name.full() : null;
    }

    /** The block of 1.8 a modern one is drawn over, or {@code state} itself. */
    public static IBlockState standIn(IBlockState state) {
        return state instanceof ModernBlockState ? ((ModernBlockState) state).standIn : state;
    }

    /** The model of a modern block, or null for a block of 1.8. */
    public static IBakedModel model(IBlockState state) {
        return state instanceof ModernBlockState ? ((ModernBlockState) state).block.model() : null;
    }

    public static void onChunkNamed(ChunkListener chunkListener) {
        listener = chunkListener;
    }

    static void chunkNamed(int chunkX, int chunkZ) {
        ChunkListener current = listener;
        if (current != null) {
            current.named(chunkX, chunkZ);
        }
    }

    private static IBlockState shared(ModernBlock block, IBlockState standIn) {
        Key key = new Key(block.name.full(), standIn);
        ModernBlockState state = STATES.get(key);
        if (state == null) {
            ModernBlockState created = new ModernBlockState(block, standIn);
            state = STATES.putIfAbsent(key, created);
            if (state == null) {
                state = created;
            }
        }
        return state;
    }
}
