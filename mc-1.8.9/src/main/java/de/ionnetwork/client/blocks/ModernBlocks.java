package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.mixin.MinecraftAssetsAccessor;
import de.ionnetwork.client.textures.ModernTextureSource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Blocks newer than 1.8, drawn from the modern client jar that the texture pack is built from.
 *
 * <p>The world never contains them. A server names them on
 * {@link de.ionnetwork.client.IonBlocksProtocol}, {@link ModernOverlay} keeps track of where they
 * are, and the chunk renderer is handed a {@link ModernBlock} in place of the 1.8 block there. Until
 * {@link #ready} (the jar may still be downloading on the first start) the client does not tell
 * servers it can do any of this.
 */
public final class ModernBlocks {

    private static volatile ModernAssets assets;
    private static volatile TextureMap atlas;
    private static volatile int generation;
    /** By state name; {@link #UNKNOWN} for those that stay the 1.8 block. */
    private static final Map<String, Object> BLOCKS = new ConcurrentHashMap<String, Object>();
    private static final Object UNKNOWN = new Object();

    private ModernBlocks() {
    }

    /**
     * Opens the modern client jar if it is on the disk; the textures come with the next resource load.
     *
     * @return whether the jar is open
     */
    public static boolean open(File gameDir) {
        if (assets != null) {
            return true;
        }
        File jar = ModernTextureSource.find(gameDir);
        if (jar == null) {
            return false;
        }
        try {
            assets = new ModernAssets(jar);
        } catch (IOException e) {
            IonClient.LOGGER.warn("Cannot open {} for the modern blocks", jar, e);
        }
        return assets != null;
    }

    /** Gets the modern blocks' sounds, in the background. */
    public static void startSounds(File gameDir) {
        ModernSoundFiles.start(gameDir, ((MinecraftAssetsAccessor) Minecraft.getMinecraft()).ionclient$assets());
    }

    /** Whether modern blocks can be drawn: the jar is open and its textures are on the block atlas. */
    public static boolean ready() {
        return atlas != null;
    }

    static ModernAssets assets() {
        return assets;
    }

    static TextureMap atlas() {
        return atlas;
    }

    /** Counts the stitchings of the block atlas; a model baked for an earlier one has stale coordinates. */
    static int generation() {
        return generation;
    }

    /** Before the block atlas is stitched: puts the modern textures on it. */
    public static void registerSprites(TextureMap map) {
        ModernAssets source = assets;
        if (source == null) {
            return;
        }
        long started = System.nanoTime();
        List<String> textures = source.blockTextures();
        textures.addAll(ModernItems.textures(source));
        for (String texture : textures) {
            map.registerSprite(ModernBlockResources.sprite(texture));
        }
        IonClient.LOGGER.info("Adding {} modern block textures to the block atlas ({} ms to list them)", textures.size(),
                (System.nanoTime() - started) / 1000000);
    }

    /** After the block atlas was stitched. */
    public static void stitched(TextureMap map) {
        if (assets != null) {
            generation++;
            atlas = map;
        }
    }

    /**
     * The block called {@code state} ({@code minecraft:cherry_stairs[facing=east,...]}), or null when
     * it cannot be drawn and the 1.8 block has to do: the jar does not know it, or the game draws it
     * with code this client has no model for.
     */
    static ModernBlock block(String state) {
        Object known = BLOCKS.get(state);
        if (known == null) {
            known = UNKNOWN;
            try {
                ModernStateName name = new ModernStateName(state);
                List<List<ModernAssets.Choice>> parts = assets.parts(name);
                if (parts != null && !parts.isEmpty()) {
                    known = new ModernBlock(name, parts, assets);
                }
            } catch (RuntimeException e) {
                IonClient.LOGGER.warn("Cannot draw {}, keeping the 1.8 block", state, e);
            }
            BLOCKS.put(state, known);
        }
        return known == UNKNOWN ? null : (ModernBlock) known;
    }
}
