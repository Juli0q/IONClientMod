package de.ionnetwork.client;

import de.ionnetwork.client.blocks.BlockView;
import de.ionnetwork.client.blocks.ModernBlockResources;
import de.ionnetwork.client.blocks.ModernBlocks;
import de.ionnetwork.client.blocks.ModernItems;
import de.ionnetwork.client.blocks.TallWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.item.ItemStack;

import java.io.File;
import java.util.List;

/**
 * What the rest of the mod calls of the modern blocks. The LabyMod addon shares the callers but does
 * not draw modern blocks, so it has a class of this name that does nothing.
 */
public final class IonBlocks {

    private IonBlocks() {
    }

    /** While the game starts, before the resource packs are read. */
    public static void start(File gameDir, List<IResourcePack> defaultPacks) {
        ModernBlocks.open(gameDir);
        defaultPacks.add(new ModernBlockResources());
        ModernBlocks.startSounds(gameDir);
    }

    /** Before the resources are reloaded for a newly built modern texture pack. */
    public static void beforeReload(File gameDir) {
        ModernBlocks.open(gameDir);
    }

    /** What to run on the client thread once a missing client jar was downloaded, or null to not download it for this. */
    public static Runnable onJar(File gameDir) {
        return () -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (ModernBlocks.open(gameDir) && !ModernBlocks.ready()) {
                // The pack did not need a reload, but the blocks' textures do.
                mc.refreshResources();
            }
            if (ModernBlocks.ready() && mc.getNetHandler() != null) {
                IonServerChannels.introduce(mc.getNetHandler().getNetworkManager());
            }
        };
    }

    /** Whether modern blocks can be drawn, which is when the server is told so. */
    static boolean ready() {
        return ModernBlocks.ready();
    }

    /** Whether blocks below y 0 and above y 255 can be shown. */
    static boolean tallWorlds() {
        return ModernBlocks.ready() && TallWorld.supported();
    }

    /** On joining a server, before it says anything. */
    public static void reset() {
        BlockView.reset();
    }

    /** The player left the settings screen. */
    public static void settingsChanged() {
        BlockView.changed();
    }

    /** A message on {@link IonBlocksProtocol#CHANNEL}. */
    public static void handle(byte[] payload) {
        BlockView.handle(payload);
    }

    /** Names the modern block that the creative inventory packet sent next holds, if it does. */
    public static void announceItem(ItemStack stack, int slot) {
        String block = BlockView.announced() ? ModernItems.nameOf(stack) : null;
        if (block != null) {
            IonServerChannels.send(Minecraft.getMinecraft().getNetHandler().getNetworkManager(),
                    IonBlocksProtocol.CHANNEL, IonBlocksProtocol.encodeItem(slot, "minecraft:" + block));
        }
    }
}
