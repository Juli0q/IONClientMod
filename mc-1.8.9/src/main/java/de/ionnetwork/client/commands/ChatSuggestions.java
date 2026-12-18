package de.ionnetwork.client.commands;

import de.ionnetwork.client.lib.brigadier.CommandDispatcher;
import de.ionnetwork.client.lib.brigadier.ParseResults;
import de.ionnetwork.client.lib.brigadier.StringReader;
import de.ionnetwork.client.lib.brigadier.context.CommandContextBuilder;
import de.ionnetwork.client.lib.brigadier.context.StringRange;
import de.ionnetwork.client.lib.brigadier.context.SuggestionContext;
import de.ionnetwork.client.lib.brigadier.exceptions.CommandSyntaxException;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestion;
import de.ionnetwork.client.lib.brigadier.suggestion.Suggestions;
import de.ionnetwork.client.lib.brigadier.suggestion.SuggestionsBuilder;
import de.ionnetwork.client.lib.brigadier.tree.CommandNode;
import de.ionnetwork.client.lib.brigadier.tree.LiteralCommandNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.network.play.client.C14PacketTabComplete;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

/**
 * The 1.13+ command line in the 1.8 chat screen: the suggestion list above the input, the grey
 * completion after the cursor, coloured arguments, and the usage or error line. It follows
 * 1.13's {@code CommandSuggestions} closely, so it behaves as players know it: suggestions appear as
 * a command is typed, Tab takes and cycles them, Up and Down choose, Escape hides the list.
 *
 * <p>Where it gets suggestions from:
 * <ul>
 * <li>A command the server sent in its tree ({@link IonCommands#dispatcher()}) is parsed here and
 *     completed from the tree, asking the server for what only it knows.</li>
 * <li>Any other command, and every command on a server that sent no tree, is completed with 1.8's
 *     own tab completion, which the proxy also answers for its commands. So are command names, to
 *     list the proxy's next to the server's.</li>
 * <li>Chat completes player names from the tab list, as on 1.13.</li>
 * </ul>
 */
public final class ChatSuggestions {

    private static final int FILL = 0xD0000000;
    private static final int MAX_ROWS = 10;
    private static final long LEGACY_TIMEOUT_MS = 2000;
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private final Minecraft mc;
    private final GuiScreen screen;
    private final FontRenderer font;
    private GuiTextField input;

    private String lastText;
    private int lastCursor = -1;
    private boolean keepSuggestions;

    private ParseResults<Object> parse;
    private CompletableFuture<Suggestions> pending;
    private SuggestionList list;
    /** The grey completion drawn after the cursor, or null. */
    private String ghost;

    private final List<String> usage = new ArrayList<String>();
    private int usageX;
    private int usageWidth;

    private String legacyText;
    private CompletableFuture<Suggestions> legacyFuture;
    private String legacySent;
    private long legacySentAt;

    public ChatSuggestions(Minecraft mc, GuiScreen screen) {
        this.mc = mc;
        this.screen = screen;
        this.font = mc.fontRendererObj;
    }

    /** The chat screen (re)created its input field. */
    public void bind(GuiTextField field) {
        this.input = field;
        ((IonTextField) field).ionclient$setFormatter(this::format);
        lastText = null;
        lastCursor = -1;
    }

    // -- keeping up with the input --

    /** Called before drawing and after input: notices edits and cursor moves. */
    public void poll() {
        if (input == null) {
            return;
        }
        int limit = IonCommands.maxChatLength();
        if (input.getMaxStringLength() != limit) {
            input.setMaxStringLength(limit);
        }
        String text = input.getText();
        int cursor = input.getCursorPosition();
        if (!text.equals(lastText) || cursor != lastCursor) {
            boolean edited = !text.equals(lastText);
            lastText = text;
            lastCursor = cursor;
            update(edited);
        }
    }

    private void update(boolean edited) {
        String text = input.getText();
        if (parse != null && !parse.getReader().getString().equals(text)) {
            parse = null;
        }
        if (!keepSuggestions) {
            ghost = null;
            list = null;
        }
        usage.clear();
        int cursor = input.getCursorPosition();
        boolean command = text.startsWith("/");
        if (!command) {
            pending = playerNames(text.substring(0, cursor));
            return;
        }
        CommandDispatcher<Object> dispatcher = IonCommands.dispatcher();
        String typed = text.substring(0, Math.max(cursor, 1));
        boolean inName = typed.indexOf(' ') < 0;
        boolean known = dispatcher != null && dispatcher.getRoot().getChild(firstWord(text)) != null;
        boolean tree = dispatcher != null && (known || inName);
        if (!tree) {
            parse = null;
        } else if (parse == null) {
            StringReader reader = new StringReader(text);
            reader.skip();
            parse = dispatcher.parse(reader, this);
        }
        if (cursor < 1 || (list != null && keepSuggestions)) {
            return;
        }

        if (tree) {
            CompletableFuture<Suggestions> fromTree = dispatcher.getCompletionSuggestions(parse, cursor);
            pending = inName ? merge(text, fromTree, legacy(typed)) : fromTree;
        } else {
            pending = legacy(typed);
        }
        final CompletableFuture<Suggestions> mine = pending;
        mine.thenRun(() -> {
            if (mine == pending) {
                updateUsage(edited, tree);
            }
        });
    }

    private void updateUsage(boolean edited, boolean checkTree) {
        if (input == null) {
            return;
        }
        if (checkTree && parse != null && input.getCursorPosition() == input.getText().length()) {
            if (pending.join().isEmpty() && !parse.getExceptions().isEmpty()) {
                int literals = 0;
                for (Map.Entry<CommandNode<Object>, CommandSyntaxException> entry : parse.getExceptions().entrySet()) {
                    if (entry.getValue().getType() == CommandSyntaxException.BUILT_IN_EXCEPTIONS.literalIncorrect()) {
                        literals++;
                    } else {
                        usage.add(CommandHighlighter.formatError(entry.getValue()));
                    }
                }
                if (literals > 0) {
                    usage.add(CommandHighlighter.formatError(CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().create()));
                }
            } else if (parse.getReader().canRead()) {
                CommandSyntaxException error = CommandHighlighter.parseError(parse);
                if (error != null) {
                    usage.add(CommandHighlighter.formatError(error));
                }
            }
        }
        usageX = 0;
        usageWidth = screen.width;
        if (usage.isEmpty() && checkTree && parse != null) {
            fillNodeUsage();
        }
        list = null;
        if (edited) {
            show();
        }
    }

    private void fillNodeUsage() {
        CommandDispatcher<Object> dispatcher = IonCommands.dispatcher();
        if (dispatcher == null) {
            return;
        }
        CommandContextBuilder<Object> context = parse.getContext();
        SuggestionContext<Object> suggestion;
        try {
            suggestion = context.findSuggestionContext(input.getCursorPosition());
        } catch (IllegalStateException noNodeBeforeCursor) {
            return;
        }
        Map<CommandNode<Object>, String> smart = dispatcher.getSmartUsage(suggestion.parent, this);
        int width = 0;
        for (Map.Entry<CommandNode<Object>, String> entry : smart.entrySet()) {
            if (!(entry.getKey() instanceof LiteralCommandNode)) {
                usage.add(EnumChatFormatting.GRAY + entry.getValue());
                width = Math.max(width, font.getStringWidth(entry.getValue()));
            }
        }
        if (!usage.isEmpty()) {
            usageX = clamp(screenX(suggestion.startPos), 0, screenX(0) + input.getWidth() - width);
            usageWidth = width;
        }
    }

    /** Shows the list for the finished suggestions, if there are any. */
    private void show() {
        if (pending == null || !pending.isDone()) {
            return;
        }
        Suggestions suggestions = pending.join();
        if (suggestions.isEmpty()) {
            return;
        }
        int width = 0;
        for (Suggestion suggestion : suggestions.getList()) {
            width = Math.max(width, font.getStringWidth(suggestion.getText()));
        }
        int x = clamp(screenX(suggestions.getRange().getStart()), 0, screenX(0) + input.getWidth() - width);
        list = new SuggestionList(x, screen.height - 12, width, sort(suggestions));
    }

    /** Suggestions that start with what is typed come first, as on 1.13. */
    private List<Suggestion> sort(Suggestions suggestions) {
        String typed = input.getText().substring(0, input.getCursorPosition());
        String word = typed.substring(lastWordStart(typed)).toLowerCase(Locale.ROOT);
        List<Suggestion> first = new ArrayList<Suggestion>();
        List<Suggestion> rest = new ArrayList<Suggestion>();
        for (Suggestion suggestion : suggestions.getList()) {
            if (suggestion.getText().startsWith(word) || suggestion.getText().startsWith("minecraft:" + word)) {
                first.add(suggestion);
            } else {
                rest.add(suggestion);
            }
        }
        first.addAll(rest);
        return first;
    }

    // -- suggestion sources --

    private CompletableFuture<Suggestions> playerNames(String typed) {
        SuggestionsBuilder builder = new SuggestionsBuilder(typed, lastWordStart(typed));
        String word = builder.getRemaining().toLowerCase(Locale.ROOT);
        if (mc.getNetHandler() != null) {
            for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
                String name = info.getGameProfile().getName();
                if (name != null && PLAYER_NAME.matcher(name).matches() && name.toLowerCase(Locale.ROOT).startsWith(word)) {
                    builder.suggest(name);
                }
            }
        }
        return builder.buildFuture();
    }

    /**
     * 1.8's tab completion for {@code typed}. One request is in flight at a time; text typed while
     * waiting is asked for when the answer comes.
     */
    private CompletableFuture<Suggestions> legacy(String typed) {
        if (legacyFuture != null && typed.equals(legacyText)) {
            return legacyFuture;
        }
        if (legacyFuture != null && !legacyFuture.isDone()) {
            legacyFuture.complete(empty());
        }
        legacyText = typed;
        legacyFuture = new CompletableFuture<Suggestions>();
        // A server that never answers must not stop completion for good.
        if (legacySent == null || System.currentTimeMillis() - legacySentAt > LEGACY_TIMEOUT_MS) {
            sendLegacy();
        }
        return legacyFuture;
    }

    private void sendLegacy() {
        if (mc.thePlayer == null) {
            legacyFuture.complete(empty());
            return;
        }
        legacySent = legacyText;
        legacySentAt = System.currentTimeMillis();
        mc.thePlayer.sendQueue.addToSendQueue(new C14PacketTabComplete(legacyText));
    }

    /** The server answered a tab completion. The matches replace the word before the cursor. */
    public void onLegacyResponse(String[] matches) {
        String answered = legacySent;
        legacySent = null;
        if (legacyFuture == null || legacyFuture.isDone()) {
            return;
        }
        if (answered == null || !answered.equals(legacyText)) {
            sendLegacy();
            return;
        }
        int start = lastWordStart(answered);
        boolean name = answered.startsWith("/") && answered.indexOf(' ') < 0;
        if (name) {
            // Command names come back with or without their '/', depending on the server.
            start = 1;
        }
        SuggestionsBuilder builder = new SuggestionsBuilder(answered, start);
        for (String match : matches) {
            String text = EnumChatFormatting.getTextWithoutFormattingCodes(match);
            if (name && text.startsWith("/")) {
                text = text.substring(1);
            }
            if (!text.isEmpty()) {
                builder.suggest(text);
            }
        }
        legacyFuture.complete(builder.build());
    }

    private static CompletableFuture<Suggestions> merge(String text, CompletableFuture<Suggestions> a, CompletableFuture<Suggestions> b) {
        return CompletableFuture.allOf(a, b).thenApply(done -> Suggestions.merge(text, Arrays.asList(a.join(), b.join())));
    }

    private static Suggestions empty() {
        return new Suggestions(StringRange.at(0), Collections.<Suggestion>emptyList());
    }

    // -- input --

    /** A key in the chat screen; true when it was used here. */
    public boolean keyPressed(int keyCode) {
        if (list != null && list.keyPressed(keyCode)) {
            return true;
        }
        if (keyCode == Keyboard.KEY_TAB) {
            show();
            return true;
        }
        return false;
    }

    public boolean mouseClicked(int mouseX, int mouseY) {
        return list != null && list.mouseClicked(mouseX, mouseY);
    }

    public boolean mouseScrolled(int mouseX, int mouseY, int delta) {
        return list != null && list.mouseScrolled(mouseX, mouseY, delta);
    }

    // -- drawing --

    /** Colours the input field's text (see {@link IonTextField}). */
    private String format(String piece, int offset) {
        if (parse == null || input == null || !parse.getReader().getString().equals(input.getText())) {
            return piece;
        }
        return CommandHighlighter.format(parse, piece, offset);
    }

    /** Draws the list or the usage; returns the tooltip under the mouse, or null. */
    public String render(int mouseX, int mouseY) {
        if (input == null) {
            return null;
        }
        drawGhost();
        if (list != null) {
            return list.render(mouseX, mouseY);
        }
        for (int i = 0; i < usage.size(); i++) {
            int y = screen.height - 14 - 13 - 12 * i;
            Gui.drawRect(usageX - 1, y, usageX + usageWidth + 1, y + 12, FILL);
            font.drawStringWithShadow(usage.get(i), usageX, y + 2, 0xFFFFFFFF);
        }
        return null;
    }

    private void drawGhost() {
        String text = input.getText();
        if (ghost == null || input.getCursorPosition() != text.length() || text.length() >= input.getMaxStringLength()) {
            return;
        }
        int x = screenX(text.length());
        if (x + font.getStringWidth(ghost) <= input.xPosition + input.getWidth()) {
            font.drawStringWithShadow(ghost, x, input.yPosition, 0xFF808080);
        }
    }

    // -- helpers --

    private int screenX(int index) {
        String text = input.getText();
        int scroll = ((IonTextField) input).ionclient$scrollOffset();
        if (index <= scroll || scroll >= text.length()) {
            return input.xPosition;
        }
        return input.xPosition + font.getStringWidth(text.substring(scroll, Math.min(index, text.length())));
    }

    private static String firstWord(String command) {
        int space = command.indexOf(' ');
        return command.substring(1, space < 0 ? command.length() : space);
    }

    private static int lastWordStart(String text) {
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == ' ') {
                start = i + 1;
            }
        }
        return start;
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, Math.max(min, max));
    }

    /** The open list of suggestions. */
    private final class SuggestionList {
        private final int x;
        private final int y;
        private final int width;
        private final int rows;
        private final String original;
        private final List<Suggestion> suggestions;
        private int offset;
        private int current;
        private boolean tabCycles;
        private int lastMouseX = Integer.MIN_VALUE;
        private int lastMouseY = Integer.MIN_VALUE;

        SuggestionList(int x, int bottom, int width, List<Suggestion> suggestions) {
            this.rows = Math.min(suggestions.size(), MAX_ROWS);
            this.x = x - 1;
            this.y = bottom - 3 - rows * 12;
            this.width = width + 1;
            this.original = input.getText();
            this.suggestions = suggestions;
            select(0);
        }

        String render(int mouseX, int mouseY) {
            boolean above = offset > 0;
            boolean below = suggestions.size() > offset + rows;
            boolean moved = mouseX != lastMouseX || mouseY != lastMouseY;
            if (moved) {
                lastMouseX = mouseX;
                lastMouseY = mouseY;
            }
            if (above || below) {
                Gui.drawRect(x, y - 1, x + width, y, FILL);
                Gui.drawRect(x, y + rows * 12, x + width, y + rows * 12 + 1, FILL);
                for (int k = 0; k < width; k += 2) {
                    if (above) {
                        Gui.drawRect(x + k, y - 1, x + k + 1, y, 0xFFFFFFFF);
                    }
                    if (below) {
                        Gui.drawRect(x + k, y + rows * 12, x + k + 1, y + rows * 12 + 1, 0xFFFFFFFF);
                    }
                }
            }
            boolean hovered = false;
            for (int row = 0; row < rows; row++) {
                Suggestion suggestion = suggestions.get(row + offset);
                int top = y + 12 * row;
                Gui.drawRect(x, top, x + width, top + 12, FILL);
                if (mouseX > x && mouseX < x + width && mouseY > top && mouseY < top + 12) {
                    if (moved) {
                        select(row + offset);
                    }
                    hovered = true;
                }
                font.drawStringWithShadow(suggestion.getText(), x + 1, top + 2,
                        row + offset == current ? 0xFFFFFF00 : 0xFFAAAAAA);
            }
            if (hovered && suggestions.get(current).getTooltip() != null) {
                return suggestions.get(current).getTooltip().getString();
            }
            return null;
        }

        boolean mouseClicked(int mouseX, int mouseY) {
            if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + rows * 12) {
                return false;
            }
            int index = (mouseY - y) / 12 + offset;
            if (index >= 0 && index < suggestions.size()) {
                select(index);
                use();
            }
            return true;
        }

        boolean mouseScrolled(int mouseX, int mouseY, int delta) {
            if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + rows * 12) {
                return false;
            }
            offset = clamp(offset - Integer.signum(delta), 0, Math.max(suggestions.size() - rows, 0));
            return true;
        }

        boolean keyPressed(int keyCode) {
            // Not a switch: under LabyMod, LWJGL 2's Keyboard is a compatibility class whose key
            // codes are plain fields, not compile-time constants.
            if (keyCode == Keyboard.KEY_UP) {
                cycle(-1);
                tabCycles = false;
                return true;
            }
            if (keyCode == Keyboard.KEY_DOWN) {
                cycle(1);
                tabCycles = false;
                return true;
            }
            if (keyCode == Keyboard.KEY_TAB) {
                if (tabCycles) {
                    cycle(GuiScreen.isShiftKeyDown() ? -1 : 1);
                }
                use();
                return true;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                list = null;
                ghost = null;
                return true;
            }
            return false;
        }

        void cycle(int step) {
            int next = current + step;
            int size = suggestions.size();
            select(next < 0 ? size - 1 : next >= size ? 0 : next);
        }

        void select(int index) {
            current = index;
            if (current < offset) {
                offset = current;
            } else if (current >= offset + rows) {
                offset = current - rows + 1;
            }
            String applied = suggestions.get(current).apply(original);
            String text = input.getText();
            ghost = applied.startsWith(text) && applied.length() > text.length() ? applied.substring(text.length()) : null;
        }

        void use() {
            Suggestion suggestion = suggestions.get(current);
            keepSuggestions = true;
            input.setText(suggestion.apply(original));
            int end = suggestion.getRange().getStart() + suggestion.getText().length();
            input.setCursorPosition(end);
            input.setSelectionPos(end);
            poll();
            select(current);
            keepSuggestions = false;
            tabCycles = true;
        }
    }
}
