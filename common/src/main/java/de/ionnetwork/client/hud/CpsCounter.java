package de.ionnetwork.client.hud;

/** Clicks per second: how many presses of a mouse button fell into the last second. */
public final class CpsCounter {

    private static final int WINDOW_MILLIS = 1000;
    /** More presses than this in one second are not a person's. */
    private static final int CAPACITY = 64;

    private final long[] times = new long[CAPACITY];
    private int next;
    private int stored;

    public synchronized void click(long nowMillis) {
        times[next] = nowMillis;
        next = (next + 1) % CAPACITY;
        if (stored < CAPACITY) {
            stored++;
        }
    }

    public synchronized int count(long nowMillis) {
        int count = 0;
        for (int i = 0; i < stored; i++) {
            long age = nowMillis - times[i];
            if (age >= 0 && age < WINDOW_MILLIS) {
                count++;
            }
        }
        return count;
    }
}
