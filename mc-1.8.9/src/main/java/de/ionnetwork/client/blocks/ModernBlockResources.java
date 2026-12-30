package de.ionnetwork.client.blocks;

import com.google.gson.JsonObject;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.util.ResourceLocation;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;

/**
 * Serves the modern jar's textures as {@code ionclient:textures/modern/<name>.png}. One of the
 * default packs, so the blocks have their textures whichever packs the player selected, and a
 * resource pack that wants to can replace them. The blocks' sounds, from {@link ModernSoundFiles}, are here as well.
 */
public final class ModernBlockResources implements IResourcePack {

    private static final String DOMAIN = "ionclient";
    private static final String FOLDER = "textures/modern/";
    private static final String IMAGE = ".png";
    private static final String ANIMATION = ".png.mcmeta";

    /** Where the block atlas finds {@code texture} ({@code block/cherry_planks}). */
    static ResourceLocation sprite(String texture) {
        return new ResourceLocation(DOMAIN, "modern/" + texture);
    }

    /** The same as a texture of its own, not on the atlas. */
    static ResourceLocation file(String texture) {
        return new ResourceLocation(DOMAIN, FOLDER + texture + IMAGE);
    }

    private static String texture(ResourceLocation location, String ending) {
        String path = location.getResourcePath();
        return DOMAIN.equals(location.getResourceDomain()) && path.startsWith(FOLDER) && path.endsWith(ending)
                ? path.substring(FOLDER.length(), path.length() - ending.length()) : null;
    }

    @Override
    public boolean resourceExists(ResourceLocation location) {
        if (ModernSoundFiles.file(location) != null) {
            return true;
        }
        ModernAssets assets = ModernBlocks.assets();
        if (assets == null) {
            return false;
        }
        String animated = texture(location, ANIMATION);
        if (animated != null) {
            return assets.animation(animated) != null;
        }
        String image = texture(location, IMAGE);
        return image != null && assets.hasTexture(image);
    }

    @Override
    public InputStream getInputStream(ResourceLocation location) throws IOException {
        File sound = ModernSoundFiles.file(location);
        if (sound != null) {
            return ModernSoundFiles.open(sound);
        }
        ModernAssets assets = ModernBlocks.assets();
        if (assets == null) {
            throw new FileNotFoundException(location.toString());
        }
        String animated = texture(location, ANIMATION);
        if (animated != null) {
            JsonObject json = new JsonObject();
            json.add("animation", assets.animation(animated));
            return new ByteArrayInputStream(json.toString().getBytes(StandardCharsets.UTF_8));
        }
        String name = texture(location, IMAGE);
        byte[] png = name == null ? null : assets.png(name);
        if (png == null) {
            throw new FileNotFoundException(location.toString());
        }
        return new ByteArrayInputStream(png);
    }

    @Override
    public Set<String> getResourceDomains() {
        return Collections.singleton(DOMAIN);
    }

    @Override
    public <T extends IMetadataSection> T getPackMetadata(IMetadataSerializer serializer, String section) {
        return null;
    }

    @Override
    public BufferedImage getPackImage() {
        return null;
    }

    @Override
    public String getPackName() {
        return "ION Modern Blocks";
    }
}
