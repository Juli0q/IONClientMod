package de.ionnetwork.client.commands;

import de.ionnetwork.client.lib.brigadier.ParseResults;
import de.ionnetwork.client.lib.brigadier.context.CommandContextBuilder;
import de.ionnetwork.client.lib.brigadier.context.ParsedArgument;
import de.ionnetwork.client.lib.brigadier.exceptions.CommandSyntaxException;

/**
 * Colours a command the way 1.13+ does in the chat box: literals grey, each argument in the next of
 * five colours, and input that does not parse red. The 1.8 text field draws the text in pieces
 * (before and after the cursor), so this colours any piece given where it starts in the input, with
 * formatting codes, which the 1.8 font renderer draws and does not count in widths.
 */
final class CommandHighlighter {

    private static final String LITERAL = "§7";
    private static final String UNPARSED = "§c";
    private static final String[] ARGUMENTS = {"§b", "§e", "§a", "§d", "§6"};

    private CommandHighlighter() {
    }

    /** {@code piece} with colour codes, where {@code piece} starts at {@code offset} in the parsed input. */
    static String format(ParseResults<Object> parse, String piece, int offset) {
        StringBuilder out = new StringBuilder(piece.length() + 16);
        int start = 0;
        int color = -1;
        CommandContextBuilder<Object> context = parse.getContext().getLastChild();
        for (ParsedArgument<Object, ?> argument : context.getArguments().values()) {
            if (++color >= ARGUMENTS.length) {
                color = 0;
            }
            int from = Math.max(argument.getRange().getStart() - offset, 0);
            if (from >= piece.length()) {
                break;
            }
            int to = Math.min(argument.getRange().getEnd() - offset, piece.length());
            if (to <= 0) {
                continue;
            }
            append(out, LITERAL, piece, start, from);
            append(out, ARGUMENTS[color], piece, from, to);
            start = to;
        }
        if (parse.getReader().canRead()) {
            int from = Math.max(parse.getReader().getCursor() - offset, 0);
            if (from < piece.length()) {
                int to = Math.min(from + parse.getReader().getRemainingLength(), piece.length());
                append(out, LITERAL, piece, start, from);
                append(out, UNPARSED, piece, from, to);
                start = to;
            }
        }
        append(out, LITERAL, piece, start, piece.length());
        return out.toString();
    }

    /** The error 1.13 shows for input that does not parse, or null when it all parsed. */
    static CommandSyntaxException parseError(ParseResults<Object> parse) {
        if (!parse.getReader().canRead()) {
            return null;
        }
        if (parse.getExceptions().size() == 1) {
            return parse.getExceptions().values().iterator().next();
        }
        return parse.getContext().getRange().isEmpty()
                ? CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownCommand().createWithContext(parse.getReader())
                : CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherUnknownArgument().createWithContext(parse.getReader());
    }

    /** An error as 1.13 words it, in red. */
    static String formatError(CommandSyntaxException error) {
        String message = error.getRawMessage().getString();
        String context = error.getContext();
        return UNPARSED + (context == null ? message : message + " at position " + error.getCursor() + ": " + context);
    }

    private static void append(StringBuilder out, String code, String piece, int from, int to) {
        if (from < to) {
            out.append(code).append(piece, from, to);
        }
    }
}
