package de.ionnetwork.client.mixin;

import de.ionnetwork.client.blocks.ModernSoundFiles;
import net.minecraft.client.audio.SoundEventAccessorComposite;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.audio.SoundRegistry;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Knows the sounds of modern blocks. A resource pack that defines one by the modern game's name wins. */
@Mixin(SoundHandler.class)
public abstract class ModernBlocksSoundHandlerMixin {

    @Shadow
    @Final
    private SoundRegistry sndRegistry;

    @Inject(method = "getSound", at = @At("HEAD"), cancellable = true)
    private void ionclient$modernBlockSound(ResourceLocation location, CallbackInfoReturnable<SoundEventAccessorComposite> cir) {
        String event = ModernSoundFiles.event(location);
        if (event != null) {
            SoundEventAccessorComposite pack = sndRegistry.getObject(new ResourceLocation(event));
            cir.setReturnValue(pack != null ? pack : ModernSoundFiles.sound(event));
        }
    }
}
