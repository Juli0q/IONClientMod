package de.ionnetwork.client.macros;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Plays the macros that were set off, tick by tick.
 *
 * <p>Servers count chat messages: vanilla adds 20 per message, takes 1 off per tick and disconnects
 * whoever gets past 200. The runner keeps the same count and holds messages back before that, with
 * room left for a message or two the player types.
 */
public final class MacroRunner {

    private static final int MESSAGE_COST = 20;
    private static final int COST_LIMIT = 160;

    /** What a version does with a message. */
    public interface Chat {
        /** Sends it as if typed into the chat box: a command when it starts with a slash. */
        void send(String message);

        /** Opens the chat box with it. */
        void open(String message);
    }

    private static final class Run {
        final IonMacro macro;
        final List<IonMacro.Message> left = new ArrayList<>();
        int wait;

        Run(IonMacro macro) {
            this.macro = macro;
        }
    }

    private final List<Run> runs = new ArrayList<>();
    private int cost;

    /** Starts the macro, or stops it when it is still running. */
    public void press(IonMacro macro) {
        for (Iterator<Run> it = runs.iterator(); it.hasNext(); ) {
            if (it.next().macro == macro) {
                it.remove();
                return;
            }
        }
        Run run = new Run(macro);
        // An empty line sends nothing, but its wait still counts.
        int wait = 0;
        for (IonMacro.Message message : macro.messages) {
            // The first line has no wait: there is nothing above it to wait for.
            wait += message == macro.messages.get(0) ? 0 : message.waitTicks;
            // Text for the chat box keeps the space at its end: "/msg " is typed on from there.
            String text = IonMacro.clean(message.text);
            if (!text.isEmpty()) {
                if (macro.openChat && message.text.endsWith(" ")) {
                    text += " ";
                }
                run.left.add(new IonMacro.Message(text, wait));
                wait = 0;
            }
            if (macro.openChat) {
                break;
            }
        }
        if (!run.left.isEmpty()) {
            run.wait = run.left.get(0).waitTicks;
            runs.add(run);
        }
    }

    public boolean running() {
        return !runs.isEmpty();
    }

    /** Once per client tick while the player is in a world. */
    public void tick(Chat chat) {
        cost = Math.max(0, cost - 1);
        for (Iterator<Run> it = runs.iterator(); it.hasNext(); ) {
            Run run = it.next();
            if (run.wait > 0 && --run.wait > 0) {
                continue;
            }
            while (!run.left.isEmpty() && run.wait == 0) {
                if (run.macro.openChat) {
                    chat.open(run.left.remove(0).text);
                    break;
                }
                if (cost + MESSAGE_COST > COST_LIMIT) {
                    break;
                }
                cost += MESSAGE_COST;
                chat.send(run.left.remove(0).text);
                if (!run.left.isEmpty()) {
                    run.wait = run.left.get(0).waitTicks;
                }
            }
            if (run.left.isEmpty()) {
                it.remove();
            }
        }
    }

    /** Out of the world: whatever was still to come is dropped. */
    public void clear() {
        runs.clear();
        cost = 0;
    }
}
