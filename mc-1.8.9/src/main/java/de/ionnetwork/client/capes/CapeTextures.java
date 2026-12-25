package de.ionnetwork.client.capes;

import com.mojang.authlib.GameProfile;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonCoins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;

import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The capes {@link IonCapes} knows of, as textures the 1.8.9 cape layer can bind.
 *
 * <p>A cape becomes a texture the first time its player is drawn and is deleted once the cache
 * lets go of it. Both happen here, on the render thread; the cache only says which.
 */
public final class CapeTextures {

    /** Capes the cache dropped, waiting for the render thread to delete their textures. */
    private static final Queue<IonCapeCache.Cape> DROPPED = new ConcurrentLinkedQueue<>();
    /** A dev run's offline session wears the capes of the account named in the environment (see {@link IonCoins}). */
    private static final UUID DEV_ID = IonCoins.playerUuid(null);
    private static int count;

    static {
        IonCapes.onDrop(DROPPED::add);
    }

    private CapeTextures() {
    }

    /** Called once at startup. OptiFine draws its own capes, so with it installed that service is left to it. */
    public static void init() {
        boolean optifine = classExists("Config") || classExists("net.optifine.Config");
        IonCapes.setShownByGame(IonCapeSource.OPTIFINE, optifine);
        if (optifine) {
            IonClient.LOGGER.info("OptiFine is installed: its capes are left to it.");
        }
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name, false, CapeTextures.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** The cape texture of the player with this profile, or null to leave them their Minecraft cape (or none). */
    public static ResourceLocation of(GameProfile profile) {
        Minecraft mc = Minecraft.getMinecraft();
        if (profile == null || !mc.isCallingFromMinecraftThread()) {
            return null;
        }
        TextureManager textures = mc.getTextureManager();
        for (IonCapeCache.Cape dropped = DROPPED.poll(); dropped != null; dropped = DROPPED.poll()) {
            if (dropped.texture != null) {
                textures.deleteTexture((ResourceLocation) dropped.texture);
                dropped.texture = null;
            }
        }

        UUID id = profile.getId();
        String name = profile.getName();
        if (DEV_ID != null && mc.thePlayer != null && mc.thePlayer.getUniqueID().equals(id)) {
            id = DEV_ID;
            name = IonCoins.playerName(name);
        }
        IonCapeCache.Cape cape = IonCapes.lookup(id, name);
        if (cape == null) {
            return null;
        }
        if (cape.texture == null) {
            cape.texture = upload(textures, cape.image);
        }
        return (ResourceLocation) cape.texture;
    }

    private static ResourceLocation upload(TextureManager textures, IonCapeImage image) {
        DynamicTexture texture = new DynamicTexture(image.width, image.height);
        System.arraycopy(image.argb(), 0, texture.getTextureData(), 0, image.width * image.height);
        texture.updateDynamicTexture();
        ResourceLocation location = new ResourceLocation(IonClient.MOD_ID, "capes/" + count++);
        textures.loadTexture(location, texture);
        image.release();
        return location;
    }
}
