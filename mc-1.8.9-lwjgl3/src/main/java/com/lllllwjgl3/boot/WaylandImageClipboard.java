package com.lllllwjgl3.boot;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWayland;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.CallbackI;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.libffi.FFICIF;
import org.lwjgl.system.libffi.LibFFI;
import org.lwjgl.system.linux.DynamicLinkLoader;
import org.lwjgl.system.linux.UNISTD;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;

/**
 * Puts a PNG on the clipboard as the game's own Wayland window.
 *
 * <p>GLFW offers text only, and {@code wl-copy} is not there inside a Flatpak. This talks to the
 * compositor over GLFW's connection, because it takes a clipboard only from the program that has
 * the focus. Everything here has its own event queue, so GLFW never sees these objects. GLFW's
 * event polling reads the connection for all queues; {@link #pump()} then handles what came in for
 * this one. There is no thread of its own waiting on a connection GLFW may close.
 *
 * <p>All methods belong on the main thread. The picture is served from the game's memory, so it
 * leaves the clipboard when the game ends, like text copied in the game.
 */
final class WaylandImageClipboard {

    private static final String MIME = "image/png";

    // Request numbers from wayland.xml. All objects are bound at version 1.
    private static final int DISPLAY_GET_REGISTRY = 1;
    private static final int REGISTRY_BIND = 0;
    private static final int SEAT_GET_POINTER = 0;
    private static final int SEAT_GET_KEYBOARD = 1;
    private static final int MANAGER_CREATE_SOURCE = 0;
    private static final int MANAGER_GET_DEVICE = 1;
    private static final int DEVICE_SET_SELECTION = 1;
    private static final int SOURCE_OFFER = 0;
    private static final int SOURCE_DESTROY = 1;
    private static final int OFFER_DESTROY = 2;

    private static WaylandImageClipboard instance;
    private static boolean failed;

    private final long display;
    private final long queue;
    private final long marshal;
    private final long construct;
    private final long addDispatcher;
    private final long destroyProxy;
    private final long dispatchPending;
    private final long library;

    private long registry;
    private long seat;
    private long manager;
    private long keyboard;
    private long pointer;
    private long device;
    /** The number of the newest input event; the compositor wants one with a clipboard change. */
    private int serial;
    private boolean hasSerial;

    private long source;
    private byte[] picture;

    /** The native side of {@link #dispatch}, made once and kept for good: libwayland holds the address. */
    private final long dispatcher = ((Dispatcher) this::dispatch).address();

    private WaylandImageClipboard() {
        display = GLFWNativeWayland.glfwGetWaylandDisplay();
        library = DynamicLinkLoader.dlopen("libwayland-client.so.0", DynamicLinkLoader.RTLD_LAZY);
        if (display == 0 || library == 0) throw new IllegalStateException("no Wayland connection");
        marshal = symbol("wl_proxy_marshal_array");
        construct = symbol("wl_proxy_marshal_array_constructor");
        addDispatcher = symbol("wl_proxy_add_dispatcher");
        destroyProxy = symbol("wl_proxy_destroy");
        dispatchPending = symbol("wl_display_dispatch_queue_pending");
        long createWrapper = symbol("wl_proxy_create_wrapper");
        long setQueue = symbol("wl_proxy_set_queue");
        long destroyWrapper = symbol("wl_proxy_wrapper_destroy");
        long registryInterface = symbol("wl_registry_interface");
        queue = JNI.invokePP(display, symbol("wl_display_create_queue"));

        // Objects take over the queue of the one that made them, so all of these end up on ours.
        long wrapper = JNI.invokePP(display, createWrapper);
        JNI.invokePPV(wrapper, queue, setQueue);
        registry = create(wrapper, DISPLAY_GET_REGISTRY, registryInterface, 0);
        JNI.invokePV(wrapper, destroyWrapper);

        roundtrip(); // The globals: the seat and the clipboard manager.
        if (seat == 0 || manager == 0) throw new IllegalStateException("no clipboard offered");
        device = create(manager, MANAGER_GET_DEVICE, symbol("wl_data_device_interface"), 0, seat);
        roundtrip(); // What input the seat has.
        roundtrip(); // "Enter" for the window that has the focus already, with the first serial.
    }

    /** Starts listening for input serials, so that the click on Copy is known by the time it counts. */
    static boolean prepare() {
        if (instance != null) return true;
        if (failed || GLFW.glfwGetPlatform() != GLFW.GLFW_PLATFORM_WAYLAND) return false;
        try {
            instance = new WaylandImageClipboard();
            return true;
        } catch (Throwable t) {
            failed = true;
            System.err.println("[LLLLLwjgl3/clipboard] No pictures through the window: " + t);
            return false;
        }
    }

    /** Offers the PNG to other programs; false when the compositor would not take it. */
    static boolean set(byte[] png) {
        return prepare() && instance.offer(png);
    }

    /** Handles the events GLFW has read for this class. Follows every event poll. */
    static void pump() {
        WaylandImageClipboard current = instance;
        if (current != null) JNI.invokePPI(current.display, current.queue, current.dispatchPending);
    }

    /** Forgets everything before GLFW closes the connection, which ends the objects on it. */
    static void close() {
        instance = null;
        failed = false;
    }

    private boolean offer(byte[] png) {
        pump();
        if (!hasSerial) return false;
        long next = create(manager, MANAGER_CREATE_SOURCE, symbol("wl_data_source_interface"), 0);
        long old = source;
        source = next;
        picture = png;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            request(next, SOURCE_OFFER, MemoryUtil.memAddress(stack.ASCII(MIME)));
        }
        request(device, DEVICE_SET_SELECTION, next, serial & 0xFFFFFFFFL);
        if (old != 0) destroy(old, SOURCE_DESTROY);
        // A refused offer is cancelled right away, which clears source again.
        roundtrip();
        return source == next;
    }

    private int dispatch(long target, int opcode, long args) {
        if (target == registry) {
            if (opcode == 0) global(MemoryUtil.memGetInt(args), MemoryUtil.memASCII(MemoryUtil.memGetAddress(args + 8)));
        } else if (target == seat) {
            if (opcode == 0) capabilities(MemoryUtil.memGetInt(args));
        } else if (target == keyboard) {
            if (opcode == 0) UNISTD.close(MemoryUtil.memGetInt(args + 8)); // keymap
            else if (opcode == 1 || opcode == 3) serial(args); // enter, key
        } else if (target == pointer) {
            if (opcode == 3) serial(args); // button
        } else if (target == device) {
            // Every clipboard change offers its content here; GLFW is the one that reads it.
            if (opcode == 0) destroy(MemoryUtil.memGetAddress(args), OFFER_DESTROY);
        } else if (target == source) {
            if (opcode == 1) { // someone pastes
                send(MemoryUtil.memGetInt(args + 8), picture);
            } else if (opcode == 2) { // something else was copied
                source = 0;
                picture = null;
                destroy(target, SOURCE_DESTROY);
            }
        }
        return 0;
    }

    private void global(int name, String type) {
        if (seat == 0 && type.equals("wl_seat")) {
            seat = bind(name, symbol("wl_seat_interface"));
        } else if (manager == 0 && type.equals("wl_data_device_manager")) {
            manager = bind(name, symbol("wl_data_device_manager_interface"));
        }
    }

    /** Now and whenever a device is plugged in or out; without one its object is dead and a new one is needed. */
    private void capabilities(int now) {
        boolean hasPointer = (now & 1) != 0, hasKeyboard = (now & 2) != 0;
        if (!hasPointer) pointer = 0;
        else if (pointer == 0) pointer = create(seat, SEAT_GET_POINTER, symbol("wl_pointer_interface"), 0);
        if (!hasKeyboard) keyboard = 0;
        else if (keyboard == 0) keyboard = create(seat, SEAT_GET_KEYBOARD, symbol("wl_keyboard_interface"), 0);
    }

    private void serial(long args) {
        serial = MemoryUtil.memGetInt(args);
        hasSerial = true;
    }

    /** Writes from a thread of its own: the reader may be slow, and the pipe holds only 64 KB. */
    private static void send(int fd, byte[] png) {
        Thread thread = new Thread(() -> {
            OutputStream out = null;
            try {
                // Opened anew, so the write blocks even when the other side made the pipe non-blocking.
                out = new FileOutputStream("/proc/self/fd/" + fd);
            } catch (IOException e) {
                System.err.println("[LLLLLwjgl3/clipboard] Could not hand over the picture: " + e);
            } finally {
                UNISTD.close(fd);
            }
            if (out == null) return;
            try (OutputStream pipe = out) {
                pipe.write(png);
            } catch (IOException e) {
                // The reader stopped early.
            }
        }, "ION Client clipboard paste");
        thread.setDaemon(true);
        thread.start();
    }

    private long bind(int name, long type) {
        // The interface's struct begins with its name.
        return create(registry, REGISTRY_BIND, type, name & 0xFFFFFFFFL, MemoryUtil.memGetAddress(type), 1, 0);
    }

    /** A request that makes an object. The new object's place among the arguments is a 0. */
    private long create(long proxy, int opcode, long type, long... args) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long made = JNI.invokePPPP(proxy, opcode, MemoryUtil.memAddress(stack.longs(args)), type, construct);
            if (made == 0) throw new IllegalStateException("Wayland request failed");
            JNI.invokePPPPI(made, dispatcher, 0L, 0L, addDispatcher);
            return made;
        }
    }

    private void request(long proxy, int opcode, long... args) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            // Never a null array: one spare argument for the requests that have none.
            ByteBuffer values = stack.calloc(8, 8 * (args.length + 1));
            for (int i = 0; i < args.length; i++) values.putLong(8 * i, args[i]);
            JNI.invokePPV(proxy, opcode, MemoryUtil.memAddress(values), marshal);
        }
    }

    private void destroy(long proxy, int opcode) {
        if (proxy == 0) return;
        request(proxy, opcode);
        JNI.invokePV(proxy, destroyProxy);
    }

    private void roundtrip() {
        if (JNI.invokePPI(display, queue, symbol("wl_display_roundtrip_queue")) < 0) {
            throw new IllegalStateException("the Wayland connection is gone");
        }
    }

    private long symbol(String name) {
        long address = DynamicLinkLoader.dlsym(library, name);
        if (address == 0) throw new IllegalStateException("libwayland-client has no " + name);
        return address;
    }

    /** {@code wl_dispatcher_func_t}: one C callback for the events of all objects. */
    @FunctionalInterface
    private interface Dispatcher extends CallbackI {

        FFICIF CIF = APIUtil.apiCreateCIF(LibFFI.FFI_DEFAULT_ABI, LibFFI.ffi_type_sint32,
                LibFFI.ffi_type_pointer, LibFFI.ffi_type_pointer, LibFFI.ffi_type_uint32,
                LibFFI.ffi_type_pointer, LibFFI.ffi_type_pointer);

        int invoke(long target, int opcode, long args);

        @Override
        default FFICIF getCallInterface() {
            return CIF;
        }

        @Override
        default void callback(long ret, long args) {
            int result = 0;
            try {
                result = invoke(MemoryUtil.memGetAddress(MemoryUtil.memGetAddress(args + 8)),
                        MemoryUtil.memGetInt(MemoryUtil.memGetAddress(args + 16)),
                        MemoryUtil.memGetAddress(MemoryUtil.memGetAddress(args + 32)));
            } catch (Throwable t) {
                // Must not travel through C code.
                System.err.println("[LLLLLwjgl3/clipboard] " + t);
            }
            APIUtil.apiClosureRet(ret, result);
        }
    }
}
