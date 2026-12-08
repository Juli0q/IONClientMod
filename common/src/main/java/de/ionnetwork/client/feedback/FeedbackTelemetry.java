package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.List;

/**
 * The part of a comment's telemetry every version reads the same way: the mod, the machine and
 * the JVM. Each version adds the game's own (position, screen, scoreboard, server) on top.
 */
public final class FeedbackTelemetry {

    private FeedbackTelemetry() {
    }

    public static JsonObject base(String modVersion, String minecraft, String loader) {
        JsonObject t = new JsonObject();
        t.addProperty("source", "ionclient");
        t.addProperty("mod", modVersion);
        t.addProperty("minecraft", minecraft);
        t.addProperty("loader", loader);
        t.addProperty("os", System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
        t.addProperty("java", System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        Runtime rt = Runtime.getRuntime();
        t.addProperty("memoryMb", (rt.totalMemory() - rt.freeMemory()) / 1_048_576 + " / " + rt.maxMemory() / 1_048_576);
        t.addProperty("cores", rt.availableProcessors());
        t.addProperty("at", java.time.Instant.now().toString());
        return t;
    }

    public static JsonArray lines(List<String> lines) {
        JsonArray out = new JsonArray();
        for (String line : lines) {
            out.add(new JsonPrimitive(FeedbackText.clip(FeedbackText.plain(line), 300)));
        }
        return out;
    }
}
