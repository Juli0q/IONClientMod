package de.ionnetwork.client;

import net.minecraft.client.resources.IResourcePack;

import java.io.File;
import java.util.List;

/**
 * The addon does not draw modern blocks. Replaces the class of the same name in mc-1.8.9, which the
 * addon build leaves out, and never tells a server that it could.
 */
public final class IonBlocks {

    private IonBlocks() {
    }

    public static void start(File gameDir, List<IResourcePack> defaultPacks) {
    }

    public static void beforeReload(File gameDir) {
    }

    public static Runnable onJar(File gameDir) {
        return null;
    }

    static boolean ready() {
        return false;
    }

    static boolean tallWorlds() {
        return false;
    }

    public static void reset() {
    }

    public static void handle(byte[] payload) {
    }
}
