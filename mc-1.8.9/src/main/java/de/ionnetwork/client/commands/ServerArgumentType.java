package de.ionnetwork.client.commands;

import de.ionnetwork.client.IonCommandsProtocol;
import de.ionnetwork.client.lib.brigadier.StringReader;
import de.ionnetwork.client.lib.brigadier.arguments.ArgumentType;
import de.ionnetwork.client.lib.brigadier.exceptions.CommandSyntaxException;

/**
 * An argument whose parser only the server knows (entity selectors, block positions, NBT...). The
 * client cannot check it, only find where it ends, from the shape the server sent with it
 * ({@link IonCommandsProtocol#SHAPE_WORD} and the others). Its suggestions come from the server.
 *
 * <p>Parsing never fails: an argument the server would reject is still one argument, and the
 * server says what is wrong with it when the command runs.
 */
final class ServerArgumentType implements ArgumentType<String> {

    private final int shape;

    ServerArgumentType(int shape) {
        this.shape = shape;
    }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        switch (shape) {
            case IonCommandsProtocol.SHAPE_GREEDY:
                reader.setCursor(reader.getTotalLength());
                break;
            case IonCommandsProtocol.SHAPE_PHRASE:
                if (reader.canRead() && StringReader.isQuotedStringStart(reader.peek())) {
                    try {
                        reader.readQuotedString();
                    } catch (CommandSyntaxException unterminated) {
                        reader.setCursor(reader.getTotalLength());
                    }
                } else {
                    skipWord(reader);
                }
                break;
            case IonCommandsProtocol.SHAPE_TWO_WORDS:
                skipWords(reader, 2);
                break;
            case IonCommandsProtocol.SHAPE_THREE_WORDS:
                skipWords(reader, 3);
                break;
            default:
                skipWord(reader);
                break;
        }
        return reader.getString().substring(start, reader.getCursor());
    }

    private static void skipWords(StringReader reader, int words) {
        skipWord(reader);
        for (int i = 1; i < words; i++) {
            if (!reader.canRead(2) || reader.peek() != ' ' || reader.peek(1) == ' ') {
                return;
            }
            reader.skip();
            skipWord(reader);
        }
    }

    /** Up to the next space that is outside quotes and brackets, so "@e[type=cow, limit=1]" is one word. */
    static void skipWord(StringReader reader) {
        int depth = 0;
        char quote = 0;
        while (reader.canRead()) {
            char c = reader.peek();
            if (quote != 0) {
                if (c == '\\') {
                    reader.skip();
                } else if (c == quote) {
                    quote = 0;
                }
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '[' || c == '{' || c == '(') {
                depth++;
            } else if ((c == ']' || c == '}' || c == ')') && depth > 0) {
                depth--;
            } else if (c == ' ' && depth == 0) {
                return;
            }
            if (reader.canRead()) {
                reader.skip();
            }
        }
    }
}
