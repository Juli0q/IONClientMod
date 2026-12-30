package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonBlocksProtocol;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.util.List;

/**
 * What the player sees of the modern blocks: whether they are drawn, which is a setting, and whether
 * the creative inventory lists them. Takes what the server says on {@link IonBlocksProtocol#CHANNEL}.
 *
 * <p>The player's own choice for the creative inventory is the lever beside it and is kept in the
 * settings. A server can set it as well, which then counts until the player pulls the lever, the
 * server says something else or the player leaves.
 */
public final class BlockView {

    private static Boolean server;
    private static boolean announced;
    private static int protocol;
    private static String version = "";

    private static final IonBlocksProtocol.Handler HANDLER = new IonBlocksProtocol.Handler() {
        @Override
        public void chunk(int chunkX, int chunkZ, List<IonBlocksProtocol.Section> sections) {
            ModernOverlay.replaceChunk(Minecraft.getMinecraft().theWorld, chunkX, chunkZ, sections);
            LodBlocks.chunkNamed(chunkX, chunkZ);
        }

        @Override
        public void blocks(int sectionX, int sectionZ, IonBlocksProtocol.Section section) {
            ModernPlacing.named(sectionX, sectionZ, section);
            ModernOverlay.update(Minecraft.getMinecraft().theWorld, sectionX, sectionZ, section);
        }

        @Override
        public void creative(int list, int serverProtocol, String serverVersion) {
            announced = true;
            protocol = serverProtocol;
            version = serverVersion;
            server = list == IonBlocksProtocol.LIST_LEGACY ? Boolean.FALSE
                    : list == IonBlocksProtocol.LIST_MODERN ? Boolean.TRUE : null;
            changed();
        }

        @Override
        public void tallChunk(int chunkX, int chunkZ, int minSection, int maxSection, List<IonBlocksProtocol.TallSection> sections) {
            TallWorld.replaceChunk(Minecraft.getMinecraft().theWorld, chunkX, chunkZ, minSection, maxSection, sections);
        }

        @Override
        public void tallBlocks(int sectionX, int sectionZ, IonBlocksProtocol.Section section, char[] legacy) {
            ModernPlacing.named(sectionX, sectionZ, section);
            TallWorld.update(Minecraft.getMinecraft().theWorld, sectionX, sectionZ, section, legacy);
        }

        @Override
        public void tallLight(int chunkX, int chunkZ, List<IonBlocksProtocol.TallSection> sections) {
            TallWorld.light(Minecraft.getMinecraft().theWorld, chunkX, chunkZ, sections);
        }
    };

    private BlockView() {
    }

    /** Takes a message from the server, on the client thread. */
    public static void handle(byte[] payload) {
        if (Minecraft.getMinecraft().theWorld == null || !ModernBlocks.ready()) {
            return;
        }
        try {
            IonBlocksProtocol.decode(payload, HANDLER);
        } catch (IllegalArgumentException e) {
            IonClient.LOGGER.warn("Ignoring a broken {} message: {}", IonBlocksProtocol.CHANNEL, e.getMessage());
        }
    }

    /** Joining a server: nothing the last one said counts any more. */
    public static void reset() {
        server = null;
        announced = false;
        protocol = 0;
        version = "";
        TallWorld.reset();
        ModernOverlay.clear();
        ModernPlacing.clear();
        ModernSounds.clear();
        changed();
    }

    /** Whether modern blocks are drawn as themselves, in the world and as items. */
    public static boolean shown() {
        return ModernBlocks.ready() && IonSettings.modernBlocks();
    }

    /** Whether this server takes modern blocks from the creative inventory. */
    public static boolean announced() {
        return announced;
    }

    /** Whether the player can take modern blocks here and sees them as such: when there is a lever. */
    public static boolean offersItems() {
        return announced && shown();
    }

    /** Which way the lever points: whether the creative inventory lists the modern blocks too. */
    public static boolean listsModern() {
        return offersItems() && (server != null ? server : IonSettings.creativeModernBlocks());
    }

    /** The server's own protocol version, as far as it told; items newer than that are not offered. */
    static int protocol() {
        return protocol;
    }

    /** The name of the server's own Minecraft version ("26.2"). */
    static String version() {
        return version;
    }

    /** The player pulls the lever. */
    public static void choose(boolean modern) {
        server = null;
        IonSettings.setCreativeModernBlocks(modern);
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the settings", e);
        }
        changed();
    }

    /** Brings the world and an open creative inventory in line with the settings and the server. */
    public static void changed() {
        ModernOverlay.show(shown());
        CreativeLever.refresh();
    }
}
