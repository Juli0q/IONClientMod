package de.ionnetwork.client.macros;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** The player's macros, in the order the list shows them. Saved with the other settings. */
public final class IonMacros {

    private static final List<IonMacro> MACROS = new ArrayList<>();

    private IonMacros() {
    }

    /** The list itself: the screens add to it and remove from it. */
    public static List<IonMacro> all() {
        return MACROS;
    }

    /**
     * The macros a key press sets off. A macro's modifiers have to be held; others may be, since the
     * player can be sneaking or sprinting. When G and CTRL + G both have one, CTRL + G gets only its own.
     *
     * @param address the current server's address, null in singleplayer
     */
    public static List<IonMacro> pressed(String key, boolean ctrl, boolean shift, boolean alt, String address) {
        List<IonMacro> found = new ArrayList<>();
        int most = 0;
        for (IonMacro macro : MACROS) {
            if (!macro.enabled || macro.key.isEmpty() || !macro.key.equals(key) || macro.ctrl && !ctrl || macro.shift && !shift
                    || macro.alt && !alt || !macro.worksOn(address)) {
                continue;
            }
            if (macro.modifiers() > most) {
                found.clear();
                most = macro.modifiers();
            }
            if (macro.modifiers() == most) {
                found.add(macro);
            }
        }
        return found;
    }

    /** Takes what {@code settings} holds; without a list in it the macros stay as they are. */
    public static void read(JsonObject settings) {
        JsonElement saved = settings.get("macros");
        if (saved == null || !saved.isJsonArray()) {
            return;
        }
        MACROS.clear();
        for (JsonElement macro : saved.getAsJsonArray()) {
            if (macro.isJsonObject()) {
                MACROS.add(IonMacro.read(macro.getAsJsonObject()));
            }
        }
    }

    public static void write(JsonObject settings) {
        JsonArray saved = new JsonArray();
        for (IonMacro macro : MACROS) {
            if (!macro.blank()) {
                saved.add(macro.write());
            }
        }
        settings.add("macros", saved);
    }
}
