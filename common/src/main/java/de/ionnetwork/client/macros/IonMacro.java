package de.ionnetwork.client.macros;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.ionnetwork.client.IonBrand;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One macro: a key, and the chat messages or commands it sends. With {@link #openChat} it is an auto
 * text instead: the key only writes the first message into the chat box, to be finished by hand.
 */
public final class IonMacro {

    /** What later versions accept as one chat message. */
    public static final int MAX_MESSAGE_LENGTH = 256;
    public static final int MAX_MESSAGES = 20;
    public static final int MAX_NAME_LENGTH = 32;
    /** Ten minutes; only a hand-edited file gets near it. */
    private static final int MAX_WAIT = 12000;

    /** One message and how long to wait before it, counted from the message above it. */
    public static final class Message {
        public String text;
        public int waitTicks;

        public Message(String text, int waitTicks) {
            this.text = text;
            this.waitTicks = waitTicks;
        }
    }

    public String name = "";
    /** The key as the running version names it in its own files, or empty for none. */
    public String key = "";
    public boolean ctrl;
    public boolean shift;
    public boolean alt;
    public boolean enabled = true;
    public boolean openChat;
    /** The servers it works on, separated by commas or spaces; empty for everywhere. */
    public String servers = "";
    /** Never empty: the editor always has a line to type in. */
    public final List<Message> messages = new ArrayList<>();

    public IonMacro() {
        messages.add(new Message("", 0));
    }

    public void bind(String key, boolean ctrl, boolean shift, boolean alt) {
        this.key = key;
        this.ctrl = ctrl;
        this.shift = shift;
        this.alt = alt;
    }

    public void unbind() {
        bind("", false, false, false);
    }

    /** Whether nothing was ever entered, so there is nothing to keep. */
    public boolean blank() {
        return name.trim().isEmpty() && key.isEmpty() && preview().isEmpty();
    }

    /** What the list calls it: its name, else what it sends. */
    public String title() {
        String title = name.trim();
        if (title.isEmpty()) {
            title = preview();
        }
        return title.isEmpty() ? "Unnamed Macro" : title;
    }

    /** Whether the list has a second line to show: without a name the messages are the title already. */
    public boolean named() {
        return !name.trim().isEmpty();
    }

    /** The messages it uses, on one line. */
    public String preview() {
        StringBuilder out = new StringBuilder();
        for (Message message : messages) {
            String text = clean(message.text);
            if (!text.isEmpty()) {
                out.append(out.length() == 0 ? "" : "  |  ").append(text);
            }
            if (openChat) {
                break;
            }
        }
        return out.toString();
    }

    /** "CTRL + G", from the key's own name in the running version. */
    public String keyLabel(String keyName) {
        if (key.isEmpty()) {
            return "None";
        }
        return (ctrl ? "CTRL + " : "") + (shift ? "SHIFT + " : "") + (alt ? "ALT + " : "") + keyName;
    }

    int modifiers() {
        return (ctrl ? 1 : 0) + (shift ? 1 : 0) + (alt ? 1 : 0);
    }

    /** Whether it works on the server at {@code address}, which is null in singleplayer. */
    public boolean worksOn(String address) {
        String wanted = servers.trim();
        if (wanted.isEmpty()) {
            return true;
        }
        if (address == null) {
            return false;
        }
        String host = host(address);
        for (String part : wanted.split("[,\\s]+")) {
            String server = host(part);
            if (server.isEmpty()) {
                continue;
            }
            if (host.equals(server) || host.endsWith("." + server)
                    || IonBrand.isIonAddress(server) && IonBrand.isIonAddress(host)) {
                return true;
            }
        }
        return false;
    }

    private static String host(String address) {
        String host = address.trim().toLowerCase(Locale.ROOT);
        int colon = host.lastIndexOf(':');
        if (colon > 0 && host.indexOf(':') == colon) {
            host = host.substring(0, colon);
        }
        return host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
    }

    /** The text as it can be sent: a server disconnects whoever sends control characters or a section sign. */
    static String clean(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= ' ' && c != 127 && c != '\u00a7') {
                out.append(c);
            }
        }
        return out.toString().trim();
    }

    // ---- the settings file ------------------------------------------------------------------

    JsonObject write() {
        JsonObject json = new JsonObject();
        json.addProperty("name", name);
        json.addProperty("key", key);
        json.addProperty("ctrl", ctrl);
        json.addProperty("shift", shift);
        json.addProperty("alt", alt);
        json.addProperty("enabled", enabled);
        json.addProperty("openChat", openChat);
        json.addProperty("servers", servers);
        JsonArray lines = new JsonArray();
        for (Message message : messages) {
            JsonObject line = new JsonObject();
            line.addProperty("text", message.text);
            line.addProperty("waitTicks", message.waitTicks);
            lines.add(line);
        }
        json.add("messages", lines);
        return json;
    }

    static IonMacro read(JsonObject json) {
        IonMacro macro = new IonMacro();
        macro.name = string(json, "name");
        macro.key = string(json, "key");
        macro.ctrl = flag(json, "ctrl", false);
        macro.shift = flag(json, "shift", false);
        macro.alt = flag(json, "alt", false);
        macro.enabled = flag(json, "enabled", true);
        macro.openChat = flag(json, "openChat", false);
        macro.servers = string(json, "servers");
        JsonElement lines = json.get("messages");
        if (lines != null && lines.isJsonArray()) {
            List<Message> read = new ArrayList<>();
            for (JsonElement line : lines.getAsJsonArray()) {
                if (line.isJsonObject() && read.size() < MAX_MESSAGES) {
                    JsonObject message = line.getAsJsonObject();
                    read.add(new Message(string(message, "text"), wait(message)));
                }
            }
            if (!read.isEmpty()) {
                macro.messages.clear();
                macro.messages.addAll(read);
            }
        }
        return macro;
    }

    private static String string(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private static boolean flag(JsonObject json, String key, boolean fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() ? value.getAsBoolean() : fallback;
    }

    private static int wait(JsonObject json) {
        JsonElement value = json.get("waitTicks");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            return 0;
        }
        return Math.max(0, Math.min(value.getAsInt(), MAX_WAIT));
    }
}
