package de.ionnetwork.client.glow;

import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * LabyMod's 1.8.9 runs on LWJGL 3, where glTexEnv with a vector is glTexEnvfv. Replaces the
 * LWJGL 2 class of the same name in mc-1.8.9, which the addon build leaves out.
 */
final class GlCompat {

    private GlCompat() {
    }

    static void texEnvColor(FloatBuffer rgba) {
        GL11.glTexEnvfv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, rgba);
    }
}
