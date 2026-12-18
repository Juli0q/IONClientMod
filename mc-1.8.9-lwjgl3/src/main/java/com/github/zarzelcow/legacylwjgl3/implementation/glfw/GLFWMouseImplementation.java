package com.github.zarzelcow.legacylwjgl3.implementation.glfw;

import org.lwjgl.glfw.*;
import com.github.zarzelcow.legacylwjgl3.implementation.input.MouseImplementation;
import org.lwjglx.input.Mouse;
import org.lwjglx.opengl.Display;
import org.lwjglx.opengl.EventQueue;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * @author Zarzelcow
 * @created 28/09/2022 - 8:58 PM
 */
public class GLFWMouseImplementation implements MouseImplementation {
    private GLFWMouseButtonCallback buttonCallback;
    private GLFWCursorPosCallback posCallback;
    private GLFWScrollCallback scrollCallback;
    private GLFWCursorEnterCallback cursorEnterCallback;
    private long windowHandle;
    private boolean grabbed;
    private boolean isInsideWindow;

    private final EventQueue event_queue = new EventQueue(Mouse.EVENT_SIZE);

    private final ByteBuffer tmp_event = ByteBuffer.allocate(Mouse.EVENT_SIZE);

    private int last_x;
    private int last_y;
    // Unscaled cursor position, so grabbed (camera) deltas keep the same sensitivity on scaled outputs.
    private double last_raw_x;
    private double last_raw_y;
    private int accum_dx;
    private int accum_dy;
    private int accum_dz;
    private double scroll_remainder;
    private byte[] button_states = new byte[this.getButtonCount()];

    @Override
    public void createMouse() {
        this.windowHandle = Display.getHandle();
        Arrays.fill(this.button_states, (byte) 0);
        this.reset();

        if (GLFW.glfwRawMouseMotionSupported() && !Mouse.getPrivilegedBoolean("org.lwjglx.input.Mouse.disableRawInput"))
            GLFW.glfwSetInputMode(this.windowHandle, GLFW.GLFW_RAW_MOUSE_MOTION, GLFW.GLFW_TRUE);

        this.buttonCallback = GLFWMouseButtonCallback.create((window, button, action, mods) -> {
            byte state = action == GLFW.GLFW_PRESS ? (byte)1 : (byte)0;
            putMouseEvent((byte) button, state, 0, System.nanoTime());
            if (button < button_states.length)
                button_states[button] = state;
        });
        this.posCallback = GLFWCursorPosCallback.create((window, xpos, ypos) -> {
            // GLFW reports logical window units; LWJGL2 callers expect framebuffer pixels.
            int x = (int) (xpos * Display.getScaleX());
            int y = Display.getHeight() - 1 - (int) (ypos * Display.getScaleY()); // I don't know why but this un-inverts the y motion of mouse inputs
            // floor, not a cast: the virtual cursor of a grabbed mouse goes negative, and a cast
            // rounds towards zero there, which swallows movement around the origin.
            int dx = (int) (Math.floor(xpos) - Math.floor(last_raw_x));
            int dy = (int) (Math.floor(last_raw_y) - Math.floor(ypos));
            last_raw_x = xpos;
            last_raw_y = ypos;
            long nanos = System.nanoTime();
            if (grabbed) {
                if (dx != 0 || dy != 0) {
                    accum_dx += dx;
                    accum_dy += dy;
                    last_x = x;
                    last_y = y;
                    putMouseEventWithCoords((byte)-1, (byte)0, dx, dy, 0, nanos);
                }
            } else if (x != last_x || y != last_y) {
                accum_dx += x - last_x;
                accum_dy += y - last_y;
                last_x = x;
                last_y = y;
                putMouseEventWithCoords((byte)-1, (byte)0, x, y, 0, nanos);
            }
        });
        this.scrollCallback = GLFWScrollCallback.create((window, xoffset, yoffset) -> {
            double scaled = scroll_remainder + yoffset * 120.0;
            int delta = (int) scaled;
            scroll_remainder = scaled - delta;
            if (delta != 0) {
                accum_dz += delta;
                putMouseEvent((byte)-1, (byte)0, delta, System.nanoTime());
            }
        });
        this.cursorEnterCallback = GLFWCursorEnterCallback.create((window, entered) -> this.isInsideWindow = entered);

        GLFW.glfwSetMouseButtonCallback(this.windowHandle, this.buttonCallback);
        GLFW.glfwSetCursorPosCallback(this.windowHandle, this.posCallback);
        GLFW.glfwSetScrollCallback(this.windowHandle, this.scrollCallback);
        GLFW.glfwSetCursorEnterCallback(this.windowHandle, this.cursorEnterCallback);

        this.last_x = Math.max(0, Display.getWidth() / 2);
        this.last_y = Math.max(0, Display.getHeight() / 2);
        setNativeCursorPosition(this.last_x, this.last_y);
    }

    private void putMouseEvent(byte button, byte state, int dz, long nanos) {
        if (grabbed)
            putMouseEventWithCoords(button, state, 0, 0, dz, nanos);
        else
            putMouseEventWithCoords(button, state, last_x, last_y, dz, nanos);
    }

    private void putMouseEventWithCoords(byte button, byte state, int coord1, int coord2, int dz, long nanos) {
        tmp_event.clear();
        tmp_event.put(button).put(state).putInt(coord1).putInt(coord2).putInt(dz).putLong(nanos);
        tmp_event.flip();
        event_queue.putEvent(tmp_event);
    }

    @Override
    public void destroyMouse() {
        GLFW.glfwSetMouseButtonCallback(this.windowHandle, null);
        GLFW.glfwSetCursorPosCallback(this.windowHandle, null);
        GLFW.glfwSetScrollCallback(this.windowHandle, null);
        GLFW.glfwSetCursorEnterCallback(this.windowHandle, null);
        this.buttonCallback.free();
        this.posCallback.free();
        this.scrollCallback.free();
        this.cursorEnterCallback.free();
        this.windowHandle = 0L;
        this.grabbed = false;
        this.isInsideWindow = false;
        this.scroll_remainder = 0.0;
        Arrays.fill(this.button_states, (byte) 0);
        this.reset();
    }

    private void reset() {
        this.event_queue.clearEvents();
        accum_dx = accum_dy = accum_dz = 0;
        scroll_remainder = 0.0;
    }
    @Override
    public void pollMouse(IntBuffer coord_buffer, ByteBuffer buttons_buffer) {
        if (grabbed) {
            coord_buffer.put(0, accum_dx);
            coord_buffer.put(1, accum_dy);
        } else {
            coord_buffer.put(0, last_x);
            coord_buffer.put(1, last_y);
        }
        coord_buffer.put(2, accum_dz);
        accum_dx = accum_dy = accum_dz = 0;
        for (int i = 0; i < button_states.length; i++)
            buttons_buffer.put(i, button_states[i]);
    }

    @Override
    public void readMouse(ByteBuffer readBuffer) {
        event_queue.copyEvents(readBuffer);
    }

    @Override
    public void setCursorPosition(int x, int y) {
        this.last_x = x;
        this.last_y = y;
        this.accum_dx = this.accum_dy = 0;
        setNativeCursorPosition(x, y);
    }

    @Override
    public void grabMouse(boolean grab) {
        GLFW.glfwSetInputMode(this.windowHandle, GLFW.GLFW_CURSOR, grab ? GLFW.GLFW_CURSOR_DISABLED : GLFW.GLFW_CURSOR_NORMAL);
        this.grabbed = grab;
        this.syncRawPosition();
        this.reset();
    }

    /**
     * Takes the position GLFW really has as the base for the next delta. Wayland cannot move the
     * cursor, so after a screen closes the cursor is not where setCursorPosition put it. Without
     * this the first movement after grabbing turned the camera by that whole distance.
     */
    private void syncRawPosition() {
        double[] px = new double[1];
        double[] py = new double[1];
        GLFW.glfwGetCursorPos(this.windowHandle, px, py);
        this.last_raw_x = px[0];
        this.last_raw_y = py[0];
    }

    private void setNativeCursorPosition(int x, int y) {
        double native_x = x / Display.getScaleX();
        double native_y = Math.max(0, Display.getHeight() - 1 - y) / Display.getScaleY();
        this.last_raw_x = native_x;
        this.last_raw_y = native_y;
        GLFW.glfwSetCursorPos(this.windowHandle, native_x, native_y);
        if (this.grabbed)
            this.syncRawPosition();
    }

    @Override
    public boolean hasWheel() {
        return true;
    }

    @Override
    public int getButtonCount() {
        return GLFW.GLFW_MOUSE_BUTTON_LAST + 1;
    }

    @Override
    public boolean isInsideWindow() {
        return this.isInsideWindow;
    }
}
