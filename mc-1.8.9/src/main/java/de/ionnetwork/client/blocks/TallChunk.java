package de.ionnetwork.client.blocks;

import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/** A chunk with the sections 1.8 has no room for; every chunk is one, by mixin. See {@link TallWorld}. */
public interface TallChunk {

    /** The extra sections by {@link TallWorld#index}, or null while the server has sent none. */
    ExtendedBlockStorage[] ionclient$tallSections();

    void ionclient$tallSections(ExtendedBlockStorage[] sections);
}
