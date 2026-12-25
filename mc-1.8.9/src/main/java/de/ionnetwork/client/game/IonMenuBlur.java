package de.ionnetwork.client.game;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.mixin.ShaderGroupAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.io.IOException;

/**
 * Menu Blur on 1.8.9: the world, and the HUD over it, blurred behind an open menu, as 1.20.5 and
 * later do it.
 *
 * <p>The blur runs where a screen draws its in-world background ({@code drawWorldBackground}, the
 * dark gradient), on what is in the frame at that moment; the gradient then goes over it as
 * always. A screen that draws no such background, like the chat, is left sharp, which is what later
 * versions do as well. The blur itself is vanilla's own {@code blur} program, run twice across and
 * twice down so the box filter comes out smooth, in a shader group of this mod's own: the game's
 * one slot for a post effect stays free for the spectator shaders.
 */
public final class IonMenuBlur {

    private static final ResourceLocation SHADER = new ResourceLocation("ionclient", "shaders/post/menu_blur.json");

    private static ShaderGroup group;
    private static int width;
    private static int height;
    private static boolean drawn;
    private static boolean failed;

    private IonMenuBlur() {
    }

    /** A new frame begins: the next menu background is blurred again. */
    public static void newFrame() {
        drawn = false;
    }

    /** Blurs the frame as it stands. Only the first call of a frame does anything. */
    public static void draw() {
        Minecraft mc = Minecraft.getMinecraft();
        if (drawn || failed || !IonVisuals.menuBlur() || mc.theWorld == null
                || !OpenGlHelper.shadersSupported || !OpenGlHelper.isFramebufferEnabled()) {
            return;
        }
        drawn = true;
        try {
            if (group == null) {
                group = new ShaderGroup(mc.getTextureManager(), mc.getResourceManager(), mc.getFramebuffer(), SHADER);
                width = -1;
            }
            if (width != mc.displayWidth || height != mc.displayHeight) {
                width = mc.displayWidth;
                height = mc.displayHeight;
                group.createBindFramebuffers(width, height);
                float radius = radius(height);
                for (Shader pass : ((ShaderGroupAccessor) group).ionclient$passes()) {
                    pass.getShaderManager().getShaderUniformOrDefault("Radius").set(radius);
                }
            }
        } catch (IOException | RuntimeException e) {
            failed = true;
            IonClient.LOGGER.warn("Menu Blur is off: its shader could not be set up", e);
            return;
        }

        // The passes copy whole frames: neither blending nor the alpha test may take pixels away.
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        group.loadShaderGroup(0.0F);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        mc.getFramebuffer().bindFramebuffer(true);
        GlStateManager.enableAlpha();
        // The passes leave the depth test off. The player in the inventory is drawn next and needs it: without
        // it the far sides of the model and the cape show through the near ones.
        GlStateManager.enableDepth();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** The blur's reach in pixels: the same share of the picture on a small window and on a 4K screen. */
    static float radius(int displayHeight) {
        return Math.max(6, Math.min(displayHeight / 120, 16));
    }
}
