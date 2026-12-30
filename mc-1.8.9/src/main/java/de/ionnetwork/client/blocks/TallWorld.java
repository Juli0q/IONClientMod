package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonBlocksProtocol;
import de.ionnetwork.client.IonClient;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.List;

/**
 * The blocks below y 0 and from y 256 up of a modern server's world.
 *
 * <p>A 1.8 chunk is an array of sixteen sections, and all of the game counts on that. So the array stays as
 * it is and the sections around it are kept beside it, on the chunk ({@link TallChunk}). The
 * {@code TallWorld*Mixin}s ask here for every position the game takes to be outside the world: the 1.8
 * block that collides and can be clicked, while {@link ModernOverlay} holds the modern block to draw. A
 * section that is null is empty and open to the sky.
 *
 * <p>The light is the server's and is never worked out here. To 1.8 the bottom of the world is at y 0, so
 * it would find everything below in the dark.
 *
 * <p>Only Ionium draws these sections; see {@link #supported}.
 */
public final class TallWorld {

    private static final int MIN = IonBlocksProtocol.TALL_MIN_SECTION;
    private static final int COUNT = IonBlocksProtocol.TALL_MAX_SECTION - MIN;
    private static final int VANILLA_SECTIONS = 16;

    /** The sections of the server's worlds. Kept from one world to the next: most have the same height. */
    private static volatile int minSection;
    private static volatile int maxSection = VANILLA_SECTIONS;
    private static Boolean supported;

    private TallWorld() {
    }

    /**
     * Whether the game was changed in all the places this needs. The server cuts nothing off on its side
     * when told so, but a client that collides with blocks it does not draw would be worse than one without
     * them. {@code -Dionclient.tallWorlds=false} turns it off; {@code force} is for trying it without Ionium.
     */
    public static synchronized boolean supported() {
        if (supported == null) {
            String wish = System.getProperty("ionclient.tallWorlds", "");
            supported = !"false".equalsIgnoreCase(wish) && TallChunk.class.isAssignableFrom(Chunk.class)
                    && WorldHook.class.isAssignableFrom(World.class) && ("force".equalsIgnoreCase(wish) || ioniumAsks());
            IonClient.LOGGER.info("Blocks outside y 0 to 255: {}", supported ? "on" : "off");
        }
        return supported;
    }

    /** Marks {@link World} once its mixin is applied. */
    public interface WorldHook {
    }

    private static boolean ioniumAsks() {
        try {
            return (Boolean) Class.forName("org.taumc.celeritas.api.ExtraSections").getMethod("isProvided").invoke(null);
        } catch (ReflectiveOperationException e) {
            return false;
        } catch (LinkageError e) {
            return false;
        }
    }

    // Reading

    public static int minSection() {
        return minSection;
    }

    public static int maxSection() {
        return maxSection;
    }

    /** Whether the game itself has no blocks at this height, whatever the server sent. */
    public static boolean outsideVanilla(int y) {
        return y < 0 || y >= VANILLA_SECTIONS << 4;
    }

    /** Whether the server's world goes on at a height where the game's own ends. */
    public static boolean contains(int y) {
        return outsideVanilla(y) && y >= minSection << 4 && y < maxSection << 4;
    }

    private static int index(int sectionY) {
        return sectionY - MIN;
    }

    /** The section at {@code sectionY}, which is outside the chunk's own array, or null. */
    public static ExtendedBlockStorage section(Chunk chunk, int sectionY) {
        ExtendedBlockStorage[] sections = ((TallChunk) chunk).ionclient$tallSections();
        int index = index(sectionY);
        return sections == null || index < 0 || index >= COUNT ? null : sections[index];
    }

    public static IBlockState state(Chunk chunk, int x, int y, int z) {
        ExtendedBlockStorage section = section(chunk, y >> 4);
        return section == null ? Blocks.air.getDefaultState() : section.get(x & 15, y & 15, z & 15);
    }

    public static int light(Chunk chunk, EnumSkyBlock type, BlockPos pos) {
        if (type == EnumSkyBlock.SKY && chunk.getWorld().provider.getHasNoSky()) {
            return 0;
        }
        ExtendedBlockStorage section = section(chunk, pos.getY() >> 4);
        if (section == null) {
            return type.defaultLightValue;
        }
        int x = pos.getX() & 15;
        int y = pos.getY() & 15;
        int z = pos.getZ() & 15;
        return type == EnumSkyBlock.SKY ? section.getExtSkylightValue(x, y, z) : section.getExtBlocklightValue(x, y, z);
    }

    // Writing, on the client thread

    /** Puts a block down and says what was there, or null when nothing changed. */
    public static IBlockState set(Chunk chunk, BlockPos pos, IBlockState state) {
        int x = pos.getX() & 15;
        int y = pos.getY();
        int z = pos.getZ() & 15;
        IBlockState before = state(chunk, x, y, z);
        if (before == state || !contains(y)) {
            return null;
        }
        World world = chunk.getWorld();
        ExtendedBlockStorage section = section(chunk, y >> 4);
        if (section == null) {
            section = put(chunk, y >> 4, lit(y >> 4, world));
        }
        section.set(x, y & 15, z, state);
        if (before.getBlock().hasTileEntity() && before.getBlock() != state.getBlock()) {
            world.removeTileEntity(pos);
        }
        if (before.getBlock().getLightOpacity() > 0 && state.getBlock().getLightOpacity() == 0) {
            // A guess until the server sends the light, so that a broken block leaves no black hole.
            section.setExtSkylightValue(x, y & 15, z, spilled(world, EnumSkyBlock.SKY, pos));
            section.setExtBlocklightValue(x, y & 15, z, spilled(world, EnumSkyBlock.BLOCK, pos));
        }
        return before;
    }

    private static int spilled(World world, EnumSkyBlock type, BlockPos pos) {
        int brightest = 0;
        for (EnumFacing side : EnumFacing.values()) {
            int light = world.getLightFor(type, pos.offset(side));
            brightest = Math.max(brightest, side == EnumFacing.UP && type == EnumSkyBlock.SKY && light == 15 ? 16 : light);
        }
        return Math.max(0, brightest - 1);
    }

    private static ExtendedBlockStorage put(Chunk chunk, int sectionY, ExtendedBlockStorage section) {
        TallChunk tall = (TallChunk) chunk;
        ExtendedBlockStorage[] sections = tall.ionclient$tallSections();
        if (sections == null) {
            sections = new ExtendedBlockStorage[COUNT];
            tall.ionclient$tallSections(sections);
        }
        sections[index(sectionY)] = section;
        return section;
    }

    /** An empty section under the open sky. The sky light is there even in worlds without a sky, whose readers skip it. */
    private static ExtendedBlockStorage lit(int sectionY, World world) {
        ExtendedBlockStorage section = new ExtendedBlockStorage(sectionY << 4, true);
        fill(section.getSkylightArray(), IonBlocksProtocol.LIGHT_FULL, null);
        return section;
    }

    /** Joining a server: its worlds have the game's own height until it says otherwise. */
    static void reset() {
        minSection = 0;
        maxSection = VANILLA_SECTIONS;
    }

    static void replaceChunk(World world, int chunkX, int chunkZ, int min, int max, List<IonBlocksProtocol.TallSection> sections) {
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        if (chunk.isEmpty() || !supported()) {
            return;
        }
        if (min != minSection || max != maxSection) {
            minSection = min;
            maxSection = max;
            IonClient.LOGGER.info("The world reaches from y {} to {}", min << 4, (max << 4) - 1);
            // The renderer was made for the old height.
            Minecraft.getMinecraft().renderGlobal.loadRenderers();
        }
        ((TallChunk) chunk).ionclient$tallSections(null);
        for (IonBlocksProtocol.TallSection sent : sections) {
            ExtendedBlockStorage section = put(chunk, sent.y, lit(sent.y, world));
            light(section, sent);
            if (sent.legacy != null) {
                section.setData(known(sent.legacy));
                section.removeInvalidBlocks();
            }
            if (sent.modern != null) {
                ModernOverlay.update(world, chunkX, chunkZ, sent.modern);
            }
        }
        for (int y = min; y < max; y++) {
            if (outsideVanilla(y << 4)) {
                redraw(world, chunkX, y, chunkZ);
            }
        }
    }

    /** Blocks this game does not have would be air to it but count as blocks. */
    private static char[] known(char[] blocks) {
        for (int i = 0; i < blocks.length; i++) {
            if (blocks[i] != 0 && Block.BLOCK_STATE_IDS.getByValue(blocks[i]) == null) {
                blocks[i] = 0;
            }
        }
        return blocks;
    }

    static void update(World world, int sectionX, int sectionZ, IonBlocksProtocol.Section named, char[] legacy) {
        if (world.getChunkFromChunkCoords(sectionX, sectionZ).isEmpty()) {
            return;
        }
        for (int i = 0; i < legacy.length; i++) {
            int position = named.positions[i];
            BlockPos pos = new BlockPos(sectionX << 4 | position & 15, named.y << 4 | position >> 8, sectionZ << 4 | position >> 4 & 15);
            IBlockState state = Block.BLOCK_STATE_IDS.getByValue(legacy[i]);
            state = state == null ? Blocks.air.getDefaultState() : state;
            ModernSounds.replacing((WorldClient) world, pos, state);
            world.setBlockState(pos, state, 3);
        }
        ModernOverlay.update(world, sectionX, sectionZ, named);
    }

    static void light(World world, int chunkX, int chunkZ, List<IonBlocksProtocol.TallSection> sections) {
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        if (chunk.isEmpty()) {
            return;
        }
        for (IonBlocksProtocol.TallSection sent : sections) {
            ExtendedBlockStorage section = section(chunk, sent.y);
            if (!contains(sent.y << 4) || section == null && sent.skyMode != IonBlocksProtocol.LIGHT_ARRAY
                    && sent.skyMode != IonBlocksProtocol.LIGHT_DARK && sent.blockMode != IonBlocksProtocol.LIGHT_ARRAY) {
                continue;
            }
            light(section == null ? put(chunk, sent.y, lit(sent.y, world)) : section, sent);
            redraw(world, chunkX, sent.y, chunkZ);
        }
    }

    private static void light(ExtendedBlockStorage section, IonBlocksProtocol.TallSection sent) {
        fill(section.getSkylightArray(), sent.skyMode, sent.sky);
        fill(section.getBlocklightArray(), sent.blockMode, sent.block);
    }

    private static void fill(NibbleArray light, int mode, byte[] bytes) {
        byte[] data = light.getData();
        if (mode == IonBlocksProtocol.LIGHT_ARRAY) {
            System.arraycopy(bytes, 0, data, 0, data.length);
        } else if (mode != IonBlocksProtocol.LIGHT_UNKNOWN) {
            java.util.Arrays.fill(data, (byte) (mode == IonBlocksProtocol.LIGHT_FULL ? 0xFF : 0));
        }
    }

    /** Has a section drawn again, and the edges of its neighbours. */
    private static void redraw(World world, int chunkX, int sectionY, int chunkZ) {
        int x = chunkX << 4;
        int y = sectionY << 4;
        int z = chunkZ << 4;
        world.markBlockRangeForRenderUpdate(x - 1, y - 1, z - 1, x + 16, y + 16, z + 16);
    }
}
