package de.ionnetwork.client.commands;

import de.ionnetwork.client.IonCommandsProtocol;
import de.ionnetwork.client.IonCommandsProtocol.Node;
import de.ionnetwork.client.IonCommandsProtocol.Tree;
import de.ionnetwork.client.lib.brigadier.Command;
import de.ionnetwork.client.lib.brigadier.arguments.ArgumentType;
import de.ionnetwork.client.lib.brigadier.arguments.BoolArgumentType;
import de.ionnetwork.client.lib.brigadier.arguments.DoubleArgumentType;
import de.ionnetwork.client.lib.brigadier.arguments.FloatArgumentType;
import de.ionnetwork.client.lib.brigadier.arguments.IntegerArgumentType;
import de.ionnetwork.client.lib.brigadier.arguments.LongArgumentType;
import de.ionnetwork.client.lib.brigadier.arguments.StringArgumentType;
import de.ionnetwork.client.lib.brigadier.builder.ArgumentBuilder;
import de.ionnetwork.client.lib.brigadier.builder.LiteralArgumentBuilder;
import de.ionnetwork.client.lib.brigadier.builder.RequiredArgumentBuilder;
import de.ionnetwork.client.lib.brigadier.suggestion.SuggestionProvider;
import de.ionnetwork.client.lib.brigadier.tree.CommandNode;
import de.ionnetwork.client.lib.brigadier.tree.RootCommandNode;

import java.nio.ByteBuffer;
import java.nio.BufferUnderflowException;

/**
 * Builds Brigadier nodes from the tree the server sent. Brigadier's own argument types are rebuilt
 * with their bounds, so the client checks them as it does on 1.13; every other parser becomes a
 * {@link ServerArgumentType}. Arguments the server marks as having its own suggestions ask it
 * through {@code serverSuggestions}.
 *
 * <p>Commands never run here: a node is executable only so that usage and errors read as on 1.13.
 */
final class CommandTreeBuilder {

    private static final Command<Object> NO_OP = context -> 0;

    private CommandTreeBuilder() {
    }

    static RootCommandNode<Object> build(Tree tree, SuggestionProvider<Object> serverSuggestions) {
        int count = tree.nodes.size();
        CommandNode<Object>[] built = newArray(count);
        RootCommandNode<Object> root = new RootCommandNode<Object>();
        built[tree.root] = root;

        // A redirect points at a node that has to exist first; children are added once all exist.
        boolean progress = true;
        while (progress) {
            progress = false;
            for (int i = 0; i < count; i++) {
                Node node = tree.nodes.get(i);
                if (built[i] != null || node.type() == IonCommandsProtocol.TYPE_ROOT) {
                    continue;
                }
                if (node.redirect >= 0 && built[node.redirect] == null) {
                    continue;
                }
                built[i] = buildNode(node, node.redirect >= 0 ? built[node.redirect] : null, serverSuggestions);
                progress = true;
            }
        }
        // Whatever is left redirects in a circle; keep it without the redirect.
        for (int i = 0; i < count; i++) {
            Node node = tree.nodes.get(i);
            if (built[i] == null && node.type() != IonCommandsProtocol.TYPE_ROOT) {
                built[i] = buildNode(node, null, serverSuggestions);
            }
        }

        for (int i = 0; i < count; i++) {
            if (built[i] == null) {
                continue;
            }
            for (int child : tree.nodes.get(i).children) {
                if (built[child] != null && !(built[child] instanceof RootCommandNode)) {
                    built[i].addChild(built[child]);
                }
            }
        }
        return root;
    }

    private static CommandNode<Object> buildNode(Node node, CommandNode<Object> redirect, SuggestionProvider<Object> serverSuggestions) {
        ArgumentBuilder<Object, ?> builder;
        if (node.type() == IonCommandsProtocol.TYPE_LITERAL) {
            builder = LiteralArgumentBuilder.literal(node.name);
        } else {
            RequiredArgumentBuilder<Object, ?> argument = RequiredArgumentBuilder.argument(node.name, argumentType(node));
            if (node.asksServer()) {
                argument.suggests(serverSuggestions);
            }
            builder = argument;
        }
        if (node.executable()) {
            builder.executes(NO_OP);
        }
        if (redirect != null) {
            builder.redirect(redirect);
        }
        return builder.build();
    }

    /** Brigadier's own types with the properties the server sent, in vanilla's encoding. */
    static ArgumentType<?> argumentType(Node node) {
        ByteBuffer props = ByteBuffer.wrap(node.properties);
        try {
            switch (node.parser) {
                case "brigadier:bool":
                    return BoolArgumentType.bool();
                case "brigadier:integer": {
                    int flags = props.get();
                    int min = (flags & 1) != 0 ? props.getInt() : Integer.MIN_VALUE;
                    int max = (flags & 2) != 0 ? props.getInt() : Integer.MAX_VALUE;
                    return IntegerArgumentType.integer(min, max);
                }
                case "brigadier:long": {
                    int flags = props.get();
                    long min = (flags & 1) != 0 ? props.getLong() : Long.MIN_VALUE;
                    long max = (flags & 2) != 0 ? props.getLong() : Long.MAX_VALUE;
                    return LongArgumentType.longArg(min, max);
                }
                case "brigadier:float": {
                    int flags = props.get();
                    float min = (flags & 1) != 0 ? props.getFloat() : -Float.MAX_VALUE;
                    float max = (flags & 2) != 0 ? props.getFloat() : Float.MAX_VALUE;
                    return FloatArgumentType.floatArg(min, max);
                }
                case "brigadier:double": {
                    int flags = props.get();
                    double min = (flags & 1) != 0 ? props.getDouble() : -Double.MAX_VALUE;
                    double max = (flags & 2) != 0 ? props.getDouble() : Double.MAX_VALUE;
                    return DoubleArgumentType.doubleArg(min, max);
                }
                case "brigadier:string": {
                    // A VarInt that is always below 128, so one byte.
                    int mode = props.get();
                    return mode == 2 ? StringArgumentType.greedyString()
                            : mode == 1 ? StringArgumentType.string() : StringArgumentType.word();
                }
                default:
                    return new ServerArgumentType(node.shape);
            }
        } catch (BufferUnderflowException | IllegalArgumentException e) {
            return new ServerArgumentType(node.shape);
        }
    }

    @SuppressWarnings("unchecked")
    private static CommandNode<Object>[] newArray(int count) {
        return (CommandNode<Object>[]) new CommandNode[count];
    }
}
