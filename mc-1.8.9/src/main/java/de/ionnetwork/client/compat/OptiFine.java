package de.ionnetwork.client.compat;

/** Whether OptiFine is installed, for what is left to it. Looks for its classes without loading them. */
public final class OptiFine {
    public static final boolean INSTALLED = classExists("Config") || classExists("net.optifine.Config");

    private OptiFine() {
    }

    private static boolean classExists(String name) {
        try {
            Class.forName(name, false, OptiFine.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }
}
