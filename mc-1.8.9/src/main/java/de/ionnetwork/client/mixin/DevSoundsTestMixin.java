package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernSoundsAutoTest;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.SoundHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells {@link ModernSoundsAutoTest}, when it runs, which sounds start. */
@Mixin(SoundHandler.class)
public abstract class DevSoundsTestMixin {

    @Inject(method = "playSound", at = @At("HEAD"))
    private void ionclient$played(ISound sound, CallbackInfo ci) {
        ModernSoundsAutoTest.played(sound);
    }
}
