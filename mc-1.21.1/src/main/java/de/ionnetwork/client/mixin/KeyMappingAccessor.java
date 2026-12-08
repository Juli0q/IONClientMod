package de.ionnetwork.client.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** Controls sorts key categories by this map and fails on a category it lacks, so ours is added. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {

    @Accessor("CATEGORY_SORT_ORDER")
    static Map<String, Integer> ionclient$categoryOrder() {
        throw new AssertionError();
    }
}
