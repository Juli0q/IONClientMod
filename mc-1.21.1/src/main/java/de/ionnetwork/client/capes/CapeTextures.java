package de.ionnetwork.client.capes;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonCoins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The capes {@link IonCapes} knows of, as textures in a player's {@link PlayerSkin}.
 *
 * <p>A cape becomes a texture the first time its player is drawn and is released once the cache
 * lets go of it. Both happen here, on the render thread; the cache only says which.
 */
public final class CapeTextures {

    private static final ResourceLocation WINGS = ResourceLocation.withDefaultNamespace("textures/entity/elytra.png");
    /** Capes the cache dropped, waiting for the render thread to release their textures. */
    private static final Queue<IonCapeCache.Cape> DROPPED = new ConcurrentLinkedQueue<>();
    /** A dev run's offline session wears the capes of the account named in the environment (see {@link IonCoins}). */
    private static final UUID DEV_ID = IonCoins.playerUuid(null);
    private static int count;

    static {
        IonCapes.onDrop(DROPPED::add);
    }

    private CapeTextures() {
    }

    /** A cape's texture, and the last skin it was put on, so a player's skin is not rebuilt every frame. */
    private static final class Worn {
        final ResourceLocation location;
        final boolean elytra;
        PlayerSkin plain;
        PlayerSkin dressed;

        Worn(ResourceLocation location, boolean elytra) {
            this.location = location;
            this.elytra = elytra;
        }

        PlayerSkin on(PlayerSkin skin) {
            if (skin != plain) {
                plain = skin;
                dressed = new PlayerSkin(skin.texture(), skin.textureUrl(), location, elytraFor(skin), skin.model(), skin.secure());
            }
            return dressed;
        }

        /**
         * An elytra takes its look from the cape's texture. A cape that only has the cape part on it
         * (LabyMod's) would leave the wings blank, so those keep what the player had.
         */
        private ResourceLocation elytraFor(PlayerSkin skin) {
            if (elytra) {
                return location;
            }
            if (skin.elytraTexture() != null) {
                return skin.elytraTexture();
            }
            return skin.capeTexture() != null ? skin.capeTexture() : WINGS;
        }
    }

    /**
     * The player's skin with the cape they wear at OptiFine, LabyMod or MinecraftCapes, or null to
     * leave the skin as it is.
     */
    public static PlayerSkin dress(AbstractClientPlayer player, PlayerSkin skin) {
        if (skin == null || !RenderSystem.isOnRenderThread()) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        TextureManager textures = mc.getTextureManager();
        for (IonCapeCache.Cape dropped = DROPPED.poll(); dropped != null; dropped = DROPPED.poll()) {
            if (dropped.texture != null) {
                textures.release(((Worn) dropped.texture).location);
                dropped.texture = null;
            }
        }

        GameProfile profile = player.getGameProfile();
        UUID id = profile.getId();
        String name = profile.getName();
        if (DEV_ID != null && player == mc.player) {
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
        return ((Worn) cape.texture).on(skin);
    }

    private static Worn upload(TextureManager textures, IonCapeImage image) {
        int[] argb = image.argb();
        NativeImage pixels = new NativeImage(NativeImage.Format.RGBA, image.width, image.height, true);
        for (int y = 0; y < image.height; y++) {
            for (int x = 0; x < image.width; x++) {
                int color = argb[y * image.width + x];
                // NativeImage takes its RGBA bytes as a little-endian int: ABGR.
                pixels.setPixelRGBA(x, y, color & 0xFF00FF00 | color >> 16 & 0xFF | (color & 0xFF) << 16);
            }
        }
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath(IonClient.MOD_ID, "capes/" + count++);
        textures.register(location, new DynamicTexture(pixels));
        image.release();
        return new Worn(location, image.elytra);
    }
}
