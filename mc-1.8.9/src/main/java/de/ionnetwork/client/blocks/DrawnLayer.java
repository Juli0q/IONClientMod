package de.ionnetwork.client.blocks;

import net.minecraft.util.EnumWorldBlockLayer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * The layer a chunk is being drawn on, for blocks that look different on each: the water around a
 * block is on another layer than the block.
 *
 * <p>Forge says it, and every renderer made for Forge sets it. Without Forge it is the layer the
 * renderer asked a block about last, which vanilla does right before drawing that block.
 */
final class DrawnLayer {

    private static final MethodHandle FORGE = forge();
    private static final ThreadLocal<EnumWorldBlockLayer> ASKED = new ThreadLocal<EnumWorldBlockLayer>();

    private DrawnLayer() {
    }

    static void asked(EnumWorldBlockLayer layer) {
        ASKED.set(layer);
    }

    static EnumWorldBlockLayer get() {
        if (FORGE != null) {
            try {
                EnumWorldBlockLayer layer = (EnumWorldBlockLayer) FORGE.invokeExact();
                if (layer != null) {
                    return layer;
                }
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
        return ASKED.get();
    }

    private static MethodHandle forge() {
        try {
            return MethodHandles.publicLookup().findStatic(Class.forName("net.minecraftforge.client.MinecraftForgeClient"),
                    "getRenderLayer", MethodType.methodType(EnumWorldBlockLayer.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
