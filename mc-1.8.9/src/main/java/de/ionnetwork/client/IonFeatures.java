package de.ionnetwork.client;

import de.ionnetwork.client.hud.IonBoardText;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S3BPacketScoreboardObjective;
import net.minecraft.network.play.server.S3CPacketUpdateScore;
import net.minecraft.network.play.server.S3DPacketDisplayScoreboard;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.scoreboard.IScoreObjectiveCriteria;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.IChatComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * What this client tells the server it can do (the capability bits of {@link IonClientHello}), and
 * the channels it listens on for it.
 *
 * <p>The 1.8.9 hooks are optional, so that OptiFine or another mod replacing a class costs one
 * feature and not the game. A feature the server acts on must therefore not be promised blind: a
 * server that believes in RGB text sends codes a plain font shows as the wrong colour, and one that
 * believes in long scoreboard strings sends packets a plain client disconnects on. Each of those is
 * tried here before it is declared, and {@code -Dionclient.<feature>=false} turns one off.
 */
public final class IonFeatures {

    private static final boolean RGB = enabled("rgb");
    private static final boolean LONG_SCOREBOARD = enabled("longScoreboard");
    private static final boolean BOSS_BARS = enabled("bossBars");

    private static volatile boolean fontDrawsRgb;
    private static volatile boolean drawsBossBars;
    private static Boolean readsRgb;
    private static Boolean readsLongScoreboard;

    private IonFeatures() {
    }

    private static boolean enabled(String feature) {
        return !"false".equalsIgnoreCase(System.getProperty("ionclient." + feature));
    }

    /** Called by the font's RGB hook whenever it runs; the title screen has drawn text long before any server is joined. */
    public static void fontDrawsRgb() {
        fontDrawsRgb = true;
    }

    /** Called once by the loader that draws {@link IonBossBars} on the HUD. */
    public static void drawsBossBars() {
        drawsBossBars = true;
    }

    /** The capability bits for the hello. */
    public static int capabilities() {
        int bits = IonClientHello.CAPABILITY_GLOW_OUTLINES | IonClientHello.CAPABILITY_MODERN_SOUND_NAMES | IonClientHello.CAPABILITY_COMMANDS
                | IonClientHello.CAPABILITY_GAME_INFO;
        if (IonBlocks.ready()) {
            bits |= IonClientHello.CAPABILITY_MODERN_BLOCKS;
        }
        if (IonBlocks.tallWorlds()) {
            bits |= IonClientHello.CAPABILITY_TALL_WORLDS;
        }
        if (bossBars()) {
            bits |= IonClientHello.CAPABILITY_BOSS_BARS;
        }
        if (rgb()) {
            bits |= IonClientHello.CAPABILITY_RGB_TEXT;
        }
        if (longScoreboard()) {
            bits |= IonClientHello.CAPABILITY_LONG_SCOREBOARD_TEXT;
        }
        return bits;
    }

    /** The channels the server may send on, for the REGISTER message. */
    public static List<String> channels() {
        List<String> channels = new ArrayList<String>();
        channels.add(IonCommandsProtocol.CHANNEL);
        channels.add(IonGameProtocol.CHANNEL);
        if (IonBlocks.ready()) {
            channels.add(IonBlocksProtocol.CHANNEL);
        }
        if (bossBars()) {
            channels.add(IonBossBarProtocol.CHANNEL);
        }
        if (longScoreboard()) {
            channels.add(IonBoardProtocol.CHANNEL);
        }
        return channels;
    }

    public static boolean bossBars() {
        return BOSS_BARS && drawsBossBars;
    }

    public static synchronized boolean rgb() {
        if (!RGB || !fontDrawsRgb) {
            return false;
        }
        if (readsRgb == null) {
            readsRgb = readsRgb();
            if (!readsRgb) {
                IonClient.LOGGER.warn("RGB text is off: another mod replaced the chat style or font code it hooks into");
            }
        }
        return readsRgb;
    }

    public static synchronized boolean longScoreboard() {
        if (!LONG_SCOREBOARD) {
            return false;
        }
        if (readsLongScoreboard == null) {
            readsLongScoreboard = readsLongScoreboard();
            if (!readsLongScoreboard) {
                IonClient.LOGGER.warn("Long scoreboard text is off: another mod replaced the scoreboard code it hooks into");
            }
        }
        return readsLongScoreboard;
    }

    /** Whether a component's {@code #rrggbb} comes out as an RGB code, and wrapped text carries one over. */
    private static boolean readsRgb() {
        try {
            String code = IonRgbText.code(0x123456);
            IChatComponent component = IChatComponent.Serializer.jsonToComponent("{\"text\":\"a\",\"color\":\"#123456\"}");
            return component.getFormattedText().startsWith(code) && code.equals(FontRenderer.getFormatFromString(code + "a"));
        } catch (Throwable e) {
            return false;
        }
    }

    /**
     * Whether strings past 1.8's limits make it through the four scoreboard packets and into a
     * scoreboard, and the board channel's text is shown.
     */
    private static boolean readsLongScoreboard() {
        String name = repeat(17);
        String title = repeat(33);
        String entry = repeat(41);
        try {
            PacketBuffer team = new PacketBuffer(Unpooled.buffer());
            team.writeString(name);
            team.writeByte(0);
            team.writeString(title);
            team.writeString(name);
            team.writeString(name);
            team.writeByte(0);
            team.writeString(title);
            team.writeByte(0);
            team.writeVarIntToBuffer(1);
            team.writeString(entry);
            new S3EPacketTeams().readPacketData(team);

            PacketBuffer objective = new PacketBuffer(Unpooled.buffer());
            objective.writeString(name);
            objective.writeByte(0);
            objective.writeString(title);
            objective.writeString(name);
            new S3BPacketScoreboardObjective().readPacketData(objective);

            PacketBuffer score = new PacketBuffer(Unpooled.buffer());
            score.writeString(entry);
            score.writeEnumValue(S3CPacketUpdateScore.Action.CHANGE);
            score.writeString(name);
            score.writeVarIntToBuffer(1);
            new S3CPacketUpdateScore().readPacketData(score);

            PacketBuffer display = new PacketBuffer(Unpooled.buffer());
            display.writeByte(1);
            display.writeString(name);
            new S3DPacketDisplayScoreboard().readPacketData(display);

            Scoreboard scoreboard = new Scoreboard();
            ScoreObjective added = scoreboard.addScoreObjective(name, IScoreObjectiveCriteria.DUMMY);
            scoreboard.getValueFromObjective(entry, added);
            ScorePlayerTeam created = scoreboard.createTeam(name);
            scoreboard.addPlayerToTeam(entry, name);

            // And the text of the board channel stands in for a team's and an objective's own.
            ((IonBoardText) created).ionclient$boardText(title, title);
            ((IonBoardText) added).ionclient$boardText(title, null);
            return title.equals(created.getColorPrefix()) && title.equals(created.getColorSuffix()) && title.equals(added.getDisplayName());
        } catch (Throwable e) {
            return false;
        }
    }

    private static String repeat(int length) {
        StringBuilder text = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            text.append('a');
        }
        return text.toString();
    }

    // -- the channels --

    /** Forgets what the last server sent: every Join Game is a new server as far as its bars and its round go. */
    public static void joined() {
        IonBossBars.clear();
        IonGameInfo.clear();
    }

    /** Handles a plugin message on the client thread; false when the channel is not one of these. */
    public static boolean handle(String channel, byte[] payload) {
        if (IonBossBarProtocol.CHANNEL.equals(channel)) {
            if (bossBars()) {
                IonBossBars.handle(payload, IonFeatures::titleText, System.currentTimeMillis());
            }
            return true;
        }
        if (IonGameProtocol.CHANNEL.equals(channel)) {
            IonGameInfo.handle(payload, System.currentTimeMillis());
            return true;
        }
        if (IonBoardProtocol.CHANNEL.equals(channel)) {
            if (longScoreboard()) {
                boardText(IonBoardProtocol.decode(payload));
            }
            return true;
        }
        return false;
    }

    private static void boardText(IonBoardProtocol.Message message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (message == null || mc.theWorld == null) {
            return;
        }
        Scoreboard scoreboard = mc.theWorld.getScoreboard();
        Object target = message.type == IonBoardProtocol.TEAM ? scoreboard.getTeam(message.name) : scoreboard.getObjective(message.name);
        if (target instanceof IonBoardText) {
            ((IonBoardText) target).ionclient$boardText(message.first, message.second);
        }
    }

    /** A bar's title as the font draws it. A title that is not a component is shown as it came. */
    private static String titleText(String json) {
        try {
            IChatComponent component = IChatComponent.Serializer.jsonToComponent(json);
            return component == null ? "" : component.getFormattedText();
        } catch (RuntimeException e) {
            return json;
        }
    }
}
