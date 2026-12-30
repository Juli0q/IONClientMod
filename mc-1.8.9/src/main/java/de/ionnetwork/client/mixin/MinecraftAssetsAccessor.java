package de.ionnetwork.client.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.io.File;

/** The launcher's assets folder. */
@Mixin(Minecraft.class)
public interface MinecraftAssetsAccessor {

    @Accessor("fileAssets")
    File ionclient$assets();
}
