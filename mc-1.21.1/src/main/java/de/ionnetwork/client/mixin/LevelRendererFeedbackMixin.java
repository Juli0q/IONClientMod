package de.ionnetwork.client.mixin;

import de.ionnetwork.client.feedback.FeedbackMarks;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tags over commented blocks and entities, once the level is drawn. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererFeedbackMixin {

    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void ionclient$drawFeedbackTags(DeltaTracker deltaTracker, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer,
                                            LightTexture lightTexture, Matrix4f frustumMatrix, Matrix4f projectionMatrix, CallbackInfo ci) {
        FeedbackMarks.drawWorld(deltaTracker.getGameTimeDeltaPartialTick(false), camera, frustumMatrix);
    }
}
