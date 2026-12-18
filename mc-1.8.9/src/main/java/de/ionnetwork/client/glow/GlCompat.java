package de.ionnetwork.client.glow;

import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * The one OpenGL call whose name differs between LWJGL 2 and 3. This is the LWJGL 2 version for
 * the Forge jar; the LabyMod addon, which runs on LWJGL 3, compiles its own class of this name.
 */
final class GlCompat {

    private GlCompat() {
    }

    static void texEnvColor(FloatBuffer rgba) {
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, rgba);
    }
}
