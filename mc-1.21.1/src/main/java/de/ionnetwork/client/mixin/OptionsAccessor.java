package de.ionnetwork.client.mixin;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets {@link OptionsKeysMixin} append the Beta Feedback key to the keys Controls lists and saves. */
@Mixin(Options.class)
public interface OptionsAccessor {

    @Mutable
    @Accessor("keyMappings")
    void ionclient$setKeyMappings(KeyMapping[] keys);
}
