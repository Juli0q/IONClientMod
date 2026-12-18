package de.ionnetwork.client.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Reaches {@code ClipboardCompat} of the LWJGL3 runtime, which is not on the compile classpath of
 * this module and does not exist on an LWJGL2 runtime. Without it both methods report failure and
 * the caller keeps to AWT.
 */
public final class ClipboardBridge {

    private static final MethodHandle GET;
    private static final MethodHandle SET;

    static {
        MethodHandle get = null, set = null;
        try {
            Class<?> compat = Class.forName("com.lllllwjgl3.boot.ClipboardCompat");
            get = MethodHandles.publicLookup().findStatic(compat, "get", MethodType.methodType(String.class));
            set = MethodHandles.publicLookup().findStatic(compat, "set", MethodType.methodType(boolean.class, String.class));
        } catch (Throwable t) {
            // LWJGL2 runtime: AWT is what there is.
        }
        GET = get;
        SET = set;
    }

    private ClipboardBridge() {
    }

    /** The clipboard text, or null when it has to be read with AWT. */
    public static String get() {
        if (GET == null) {
            return null;
        }
        try {
            return (String) GET.invokeExact();
        } catch (Throwable t) {
            return null;
        }
    }

    /** True when the text is on the clipboard; false when it has to be put there with AWT. */
    public static boolean set(String text) {
        if (SET == null || text == null || text.isEmpty()) {
            return false;
        }
        try {
            return (boolean) SET.invokeExact(text);
        } catch (Throwable t) {
            return false;
        }
    }
}
