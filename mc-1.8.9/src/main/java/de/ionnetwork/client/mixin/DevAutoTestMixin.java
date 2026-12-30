package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonBoardProtocol;
import de.ionnetwork.client.IonBossBarProtocol;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonClientHello;
import de.ionnetwork.client.IonFeatures;
import de.ionnetwork.client.IonRgbText;
import io.netty.buffer.Unpooled;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.server.S3BPacketScoreboardObjective;
import net.minecraft.network.play.server.S3CPacketUpdateScore;
import net.minecraft.network.play.server.S3DPacketDisplayScoreboard;
import net.minecraft.network.play.server.S3EPacketTeams;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import java.util.UUID;
import de.ionnetwork.client.blocks.ModernBlocksAutoTest;
import de.ionnetwork.client.blocks.ModernSoundsAutoTest;
import de.ionnetwork.client.blocks.TallWorldAutoTest;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import de.ionnetwork.client.feedback.Feedback;
import de.ionnetwork.client.feedback.FeedbackGame;
import de.ionnetwork.client.feedback.FeedbackListScreen;
import de.ionnetwork.client.feedback.FeedbackScreen;
import de.ionnetwork.client.feedback.FeedbackTarget;
import de.ionnetwork.client.screenshots.ScreenshotViewScreen;
import de.ionnetwork.client.screenshots.ScreenshotsScreen;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;

/**
 * Development self-test, inert unless {@code IONCLIENT_AUTOTEST=1} is in the environment (or
 * {@code -Dionclient.autotest=true} is passed): once the main menu is up it opens the
 * multiplayer screen, waits for the ping, saves {@code screenshots/ionclient-autotest.png}, then
 * shows Options and the ION Client settings ({@code ionclient-autotest-options.png},
 * {@code ionclient-autotest-settings.png}, and scrolled to its end
 * {@code ionclient-autotest-settings-scrolled.png}) and quits. Used to eyeball the pinned entry and
 * the settings without a person at the keyboard.
 *
 * <p>{@code IONCLIENT_AUTOTEST=capes} opens a flat creative world and saves
 * {@code ionclient-autotest-cape.png}, the player from behind. The dev session is offline and has no
 * cape anywhere, so name a real account with {@code IONCLIENT_DEV_UUID} and {@code IONCLIENT_DEV_NAME}.
 *
 * <p>{@code IONCLIENT_AUTOTEST=glow} instead opens a flat creative world, summons a few entities
 * (one behind a wall, one dropped item), puts the player on a red team, raises the 1.9 glowing flag
 * on the server-side entities so it arrives through the metadata packet, plays a modern-named sound,
 * and saves {@code ionclient-autotest-glow.png} (third person) and
 * {@code ionclient-autotest-glow-firstperson.png}.
 *
 * <p>{@code IONCLIENT_AUTOTEST=hud} opens the same kind of world and shows what a modern server
 * sends: four boss bars on their channel, RGB text in chat (as a component and as codes in plain
 * text, one line long enough to wrap), a title, and a sidebar whose packets are read from bytes
 * with strings past 1.8's limits, one team's text arriving on the board channel. It logs the
 * capability bits and saves {@code ionclient-autotest-hud.png}.
 *
 * <p>{@code IONCLIENT_AUTOTEST=modernblocks} is {@link ModernBlocksAutoTest}, {@code tallworld} is
 * {@link TallWorldAutoTest}, {@code modernsounds} is {@link ModernSoundsAutoTest}.
 *
 * <p>{@code IONCLIENT_AUTOTEST=screenshots} opens the screenshot viewer from the main menu, then
 * the newest screenshot in the full view, and copies it to the clipboard, saving
 * {@code ionclient-shots-list.png}, {@code ionclient-shots-view.png} and
 * {@code ionclient-shots-copied.png} and logging how the copy went. Last it opens a flat world for
 * the pause menu with its Screenshots button ({@code ionclient-shots-pause.png}).
 */
@Mixin(Minecraft.class)
public abstract class DevAutoTestMixin {

    @Shadow
    public GuiScreen currentScreen;

    @Shadow
    public int displayWidth;

    @Shadow
    public int displayHeight;

    @Shadow
    public File mcDataDir;

    @Shadow
    public GameSettings gameSettings;

    @Shadow
    public abstract void displayGuiScreen(GuiScreen screen);

    @Shadow
    public abstract Framebuffer getFramebuffer();

    @Shadow
    public abstract void shutdown();

    @Shadow
    public EntityPlayerSP thePlayer;

    @Shadow
    public abstract void launchIntegratedServer(String folderName, String worldName, WorldSettings settings);

    @Shadow
    public abstract IntegratedServer getIntegratedServer();

    @Unique
    private static final boolean ionclient$ENABLED = "1".equals(System.getenv("IONCLIENT_AUTOTEST")) || Boolean.getBoolean("ionclient.autotest");

    @Unique
    private static final boolean ionclient$GLOW_TEST = "glow".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final boolean ionclient$HUD_TEST = "hud".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final boolean ionclient$FEEDBACK_TEST = "feedback".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final boolean ionclient$CAPES_TEST = "capes".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final boolean ionclient$BLOCKS_TEST = "modernblocks".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private ModernBlocksAutoTest ionclient$blocksTest;

    @Unique
    private static final boolean ionclient$TALL_TEST = "tallworld".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private TallWorldAutoTest ionclient$tallTest;

    @Unique
    private static final boolean ionclient$SOUNDS_TEST = "modernsounds".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private ModernSoundsAutoTest ionclient$soundsTest;

    @Unique
    private static final boolean ionclient$SHOTS_TEST = "screenshots".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static volatile String ionclient$sent;

    @Unique
    private int ionclient$glowStep;

    @Unique
    private int ionclient$glowTicks;

    @Unique
    private int ionclient$ticksOnScreen;

    @Unique
    private int ionclient$ticksOnTitle;

    @Unique
    private boolean ionclient$opened;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void ionclient$autoTest(CallbackInfo ci) {
        if (ionclient$BLOCKS_TEST) {
            if (ionclient$blocksTest == null) {
                ionclient$blocksTest = new ModernBlocksAutoTest((Minecraft) (Object) this);
            }
            if (ionclient$blocksTest.tick()) {
                shutdown();
            }
            return;
        }
        if (ionclient$TALL_TEST) {
            if (ionclient$tallTest == null) {
                ionclient$tallTest = new TallWorldAutoTest((Minecraft) (Object) this);
            }
            if (ionclient$tallTest.tick()) {
                shutdown();
            }
            return;
        }
        if (ionclient$SOUNDS_TEST) {
            if (ionclient$soundsTest == null) {
                ionclient$soundsTest = new ModernSoundsAutoTest((Minecraft) (Object) this);
            }
            if (ionclient$soundsTest.tick()) {
                shutdown();
            }
            return;
        }
        if (ionclient$GLOW_TEST) {
            ionclient$glowTest();
            return;
        }
        if (ionclient$FEEDBACK_TEST) {
            ionclient$feedbackTest();
            return;
        }
        if (ionclient$HUD_TEST) {
            ionclient$hudTest();
            return;
        }
        if (ionclient$CAPES_TEST) {
            ionclient$capesTest();
            return;
        }
        if (ionclient$SHOTS_TEST) {
            ionclient$screenshotsTest();
            return;
        }
        if (!ionclient$ENABLED) {
            return;
        }
        if (!ionclient$opened) {
            if (currentScreen instanceof GuiMainMenu && ++ionclient$ticksOnTitle == 80) {
                IonClient.LOGGER.info("[autotest] saving title screenshot, opening the multiplayer screen");
                ScreenShotHelper.saveScreenshot(mcDataDir, "ionclient-autotest-title.png", displayWidth, displayHeight, getFramebuffer());
                ionclient$opened = true;
                displayGuiScreen(new GuiMultiplayer(currentScreen));
            }
            return;
        }
        if (currentScreen instanceof GuiMultiplayer && ++ionclient$ticksOnScreen == 120) {
            ionclient$shoot("ionclient-autotest.png");
            displayGuiScreen(new GuiOptions(new GuiMainMenu(), gameSettings));
            ionclient$ticksOnScreen = 0;
        } else if (currentScreen instanceof GuiOptions && ++ionclient$ticksOnScreen == 20) {
            ionclient$shoot("ionclient-autotest-options.png");
            displayGuiScreen(new IonSettingsScreen(currentScreen));
            ionclient$ticksOnScreen = 0;
        } else if (currentScreen instanceof IonSettingsScreen) {
            ionclient$ticksOnScreen++;
            if (ionclient$ticksOnScreen == 20) {
                ionclient$shoot("ionclient-autotest-settings.png");
                ((IonSettingsScreen) currentScreen).scrollTo(Integer.MAX_VALUE);
            } else if (ionclient$ticksOnScreen == 30) {
                ionclient$shoot("ionclient-autotest-settings-scrolled.png");
                IonClient.LOGGER.info("[autotest] done, quitting");
                shutdown();
            }
        }
    }

    @Unique
    private void ionclient$capesTest() {
        ionclient$glowTicks++;
        switch (ionclient$glowStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$glowTicks >= 80) {
                    IonClient.LOGGER.info("[autotest] opening a flat world for the capes test");
                    launchIntegratedServer("ionclient-autotest", "ionclient-autotest",
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                    ionclient$glowStep(1);
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen == null && ionclient$glowTicks >= 60) {
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 8.0F;
                    gameSettings.thirdPersonView = 1;
                    thePlayer.sendChatMessage("/time set 6000");
                    thePlayer.sendChatMessage("/gamerule doDaylightCycle false");
                    ionclient$glowStep(2);
                }
                break;
            case 2:
                // Long enough for the lookup to come back and the cape to settle on the player's back.
                if (ionclient$glowTicks >= 120) {
                    ionclient$shoot("ionclient-autotest-cape.png");
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    shutdown();
                }
                break;
            default:
                break;
        }
    }

    @Unique
    private void ionclient$glowTest() {
        ionclient$glowTicks++;
        switch (ionclient$glowStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$glowTicks >= 80) {
                    IonClient.LOGGER.info("[autotest] opening a flat world for the glow test");
                    launchIntegratedServer("ionclient-autotest", "ionclient-autotest",
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                    ionclient$glowStep(1);
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen == null && ionclient$glowTicks >= 60) {
                    IonClient.LOGGER.info("[autotest] in the world, summoning entities");
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 8.0F;
                    gameSettings.thirdPersonView = 1;
                    for (String command : new String[]{
                            "/time set 6000", "/gamerule doDaylightCycle false", "/gamerule doMobSpawning false",
                            "/fill ~-1 ~ ~5 ~1 ~2 ~5 stone",
                            "/summon Zombie ~-2 ~ ~3 {NoAI:1b}",
                            "/summon Villager ~2 ~ ~3 {NoAI:1b}",
                            "/summon Zombie ~ ~ ~8 {NoAI:1b}",
                            "/summon Item ~ ~1 ~2 {Item:{id:\"minecraft:diamond_sword\",Count:1b},PickupDelay:32767s}",
                            "/scoreboard teams add red", "/scoreboard teams option red color red", "/scoreboard teams join red @p",
                            "/scoreboard teams add blue", "/scoreboard teams option blue color blue",
                            "/scoreboard teams join blue @e[type=Villager]"}) {
                        thePlayer.sendChatMessage(command);
                    }
                    ionclient$glowStep(2);
                }
                break;
            case 2:
                if (ionclient$glowTicks >= 40) {
                    IonClient.LOGGER.info("[autotest] raising the glowing flag on the server's entities");
                    IntegratedServer server = getIntegratedServer();
                    for (WorldServer world : server.worldServers) {
                        for (Entity entity : world.loadedEntityList) {
                            byte flags = entity.getDataWatcher().getWatchableObjectByte(0);
                            entity.getDataWatcher().updateObject(0, (byte) (flags | 1 << 6));
                        }
                    }
                    thePlayer.sendChatMessage("/playsound entity.player.levelup @p");
                    ionclient$glowStep(3);
                }
                break;
            case 3:
                if (ionclient$glowTicks >= 40) {
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 8.0F;
                    ionclient$shoot("ionclient-autotest-glow.png");
                    gameSettings.thirdPersonView = 0;
                    ionclient$glowStep(4);
                }
                break;
            case 4:
                if (ionclient$glowTicks >= 10) {
                    ionclient$shoot("ionclient-autotest-glow-firstperson.png");
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    shutdown();
                }
                break;
            default:
                break;
        }
    }

    /** {@code IONCLIENT_AUTOTEST=hud}: boss bars, RGB text and long scoreboard text, as a modern server sends them. */
    @Unique
    private void ionclient$hudTest() {
        ionclient$glowTicks++;
        // Never leave a window behind: say why, show it and quit.
        if (ionclient$glowStep == 99) {
            if (ionclient$glowTicks == 10) {
                ionclient$shoot("ionclient-autotest-hud-failed.png");
                shutdown();
            }
            return;
        }
        if (currentScreen instanceof GuiDisconnected || ionclient$glowTicks > 1200) {
            IonClient.LOGGER.error("[autotest] hud FAIL: {}", currentScreen instanceof GuiDisconnected ? "disconnected" : "timed out");
            ionclient$glowStep(99);
            return;
        }
        switch (ionclient$glowStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$glowTicks >= 80) {
                    launchIntegratedServer("ionclient-hud", "ionclient-hud",
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                    ionclient$glowStep(1);
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen instanceof GuiIngameMenu) {
                    displayGuiScreen(null);
                }
                if (thePlayer != null && currentScreen == null && ionclient$glowTicks >= 60) {
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 10.0F;
                    // The window is rarely focused in a self-test, and the pause menu would cover the HUD.
                    gameSettings.pauseOnLostFocus = false;
                    thePlayer.sendChatMessage("/time set 6000");
                    thePlayer.sendChatMessage("/gamerule doDaylightCycle false");
                    ionclient$glowStep(2);
                }
                break;
            case 2:
                if (ionclient$glowTicks >= 20) {
                    int capabilities = IonFeatures.capabilities();
                    int wanted = IonClientHello.CAPABILITY_BOSS_BARS | IonClientHello.CAPABILITY_RGB_TEXT | IonClientHello.CAPABILITY_LONG_SCOREBOARD_TEXT;
                    IonClient.LOGGER.info("[autotest] capabilities {} ({}), channels {}", Integer.toBinaryString(capabilities),
                            (capabilities & wanted) == wanted ? "PASS" : "FAIL", IonFeatures.channels());
                    try {
                        ionclient$hudContent();
                        IonClient.LOGGER.info("[autotest] hud content sent (PASS)");
                    } catch (Exception e) {
                        IonClient.LOGGER.error("[autotest] hud content FAIL", e);
                    }
                    ionclient$glowStep(3);
                }
                break;
            case 3:
                if (ionclient$glowTicks >= 30) {
                    ionclient$shoot("ionclient-autotest-hud.png");
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    shutdown();
                }
                break;
            default:
                break;
        }
    }

    @Unique
    private void ionclient$hudContent() throws java.io.IOException {
        Minecraft mc = Minecraft.getMinecraft();
        NetHandlerPlayClient net = thePlayer.sendQueue;

        // Boss bars: one of each kind of thing a 1.8 bar cannot say.
        String[][] bars = {
            {"{\"text\":\"Runde 3\",\"color\":\"#8c9eff\",\"bold\":true}", "1.0", "0", "0"},
            {"{\"text\":\"Challenge: \",\"extra\":[{\"text\":\"12/20 Kills\",\"color\":\"#00b7ec\"}]}", "0.6", "1", "2"},
            {"\"Karte wird geladen\"", "0.3", "3", "4"},
            {"{\"text\":\"BuildSwap\",\"color\":\"yellow\"}", "0.85", "4", "1"},
        };
        for (int index = 0; index < bars.length; index++) {
            IonFeatures.handle(IonBossBarProtocol.CHANNEL, IonBossBarProtocol.add(new UUID(7, index), bars[index][0],
                    Float.parseFloat(bars[index][1]), Integer.parseInt(bars[index][2]), Integer.parseInt(bars[index][3]), 0));
        }
        IonFeatures.handle(IonBossBarProtocol.CHANNEL, IonBossBarProtocol.health(new UUID(7, 3), 0.5f));

        // Chat: RGB as a component colour, as codes in plain text, and across a wrap.
        mc.ingameGUI.getChatGUI().printChatMessage(IChatComponent.Serializer.jsonToComponent(
                "{\"text\":\"\",\"extra\":[" + ionclient$gradientJson("ION Network", 0x8C9EFF, 0xFF7AD9, true)
                        + ",{\"text\":\" in sixteen million colours, \",\"color\":\"#ffb74d\"}"
                        + ",{\"text\":\"and one of the sixteen\",\"color\":\"green\"}]}"));
        mc.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText(
                IonRgbText.code(0x4DD0E1) + "Codes in plain text " + IonRgbText.code(0xFF8A65) + "\u00a7lin bold\u00a7r and back to white"));
        mc.ingameGUI.getChatGUI().printChatMessage(IChatComponent.Serializer.jsonToComponent(
                "{\"text\":\"A line long enough to wrap keeps its colour on the second line, because the code is carried over whole "
                        + "and not as the last of its six digits, which would be black here.\",\"color\":\"#e91e63\"}"));

        mc.ingameGUI.displayTitle(null, null, 5, 200, 5);
        mc.ingameGUI.displayTitle(IChatComponent.Serializer.jsonToComponent(
                "{\"text\":\"\",\"extra\":[" + ionclient$gradientJson("Bowbash", 0xFFD54F, 0xFF5252, false) + "]}").getFormattedText(), null, 0, 0, 0);

        // The sidebar, through the packets' own decoders.
        PacketBuffer objective = new PacketBuffer(Unpooled.buffer());
        objective.writeString("ionclient_board_17");
        objective.writeByte(0);
        objective.writeString(ionclient$gradient("ION Network", 0x8C9EFF, 0xFF7AD9) + " \u00a77\u00bb " + IonRgbText.code(0xFFD54F) + "Bowbash");
        objective.writeString("integer");
        S3BPacketScoreboardObjective objectivePacket = new S3BPacketScoreboardObjective();
        objectivePacket.readPacketData(objective);
        objectivePacket.processPacket(net);

        PacketBuffer display = new PacketBuffer(Unpooled.buffer());
        display.writeByte(1);
        display.writeString("ionclient_board_17");
        S3DPacketDisplayScoreboard displayPacket = new S3DPacketDisplayScoreboard();
        displayPacket.readPacketData(display);
        displayPacket.processPacket(net);

        String[] lines = {
            "\u00a77Karte: " + IonRgbText.code(0x80CBC4) + "Verlassene Sternwarte am Meer",
            "\u00a77Team: " + ionclient$gradient("Die Unaufhaltsamen", 0xFF5252, 0xFFD54F),
            "\u00a77Kills: \u00a7f12  \u00a77Tode: \u00a7f3  \u00a77Serie: \u00a7a5",
            "\u00a78cut to sixteen..",
        };
        for (int index = 0; index < lines.length; index++) {
            String entry = "\u00a7" + index + "\u00a7r";
            PacketBuffer team = new PacketBuffer(Unpooled.buffer());
            team.writeString("line" + index);
            team.writeByte(0);
            team.writeString("line" + index);
            team.writeString(lines[index]);
            team.writeString("");
            team.writeByte(0);
            team.writeString("always");
            team.writeByte(-1);
            team.writeVarIntToBuffer(1);
            team.writeString(entry);
            S3EPacketTeams teamPacket = new S3EPacketTeams();
            teamPacket.readPacketData(team);
            teamPacket.processPacket(net);

            PacketBuffer score = new PacketBuffer(Unpooled.buffer());
            score.writeString(entry);
            score.writeEnumValue(S3CPacketUpdateScore.Action.CHANGE);
            score.writeString("ionclient_board_17");
            score.writeVarIntToBuffer(lines.length - index);
            S3CPacketUpdateScore scorePacket = new S3CPacketUpdateScore();
            scorePacket.readPacketData(score);
            scorePacket.processPacket(net);
        }
        // What a modern server adds for the line ViaBackwards cut.
        IonFeatures.handle(IonBoardProtocol.CHANNEL, IonBoardProtocol.team("line3",
                "\u00a77From the board channel: " + IonRgbText.code(0xB39DDB) + "the whole line, not sixteen characters", ""));
    }

    /** {@code text} letter by letter from one colour to another, as codes in plain text. */
    @Unique
    private static String ionclient$gradient(String text, int from, int to) {
        StringBuilder out = new StringBuilder();
        for (int index = 0; index < text.length(); index++) {
            out.append(IonRgbText.code(ionclient$mix(from, to, index, text.length()))).append(text.charAt(index));
        }
        return out.toString();
    }

    /** The same as the components of an {@code extra} list. */
    @Unique
    private static String ionclient$gradientJson(String text, int from, int to, boolean bold) {
        StringBuilder out = new StringBuilder();
        for (int index = 0; index < text.length(); index++) {
            if (index > 0) {
                out.append(',');
            }
            out.append("{\"text\":\"").append(text.charAt(index)).append("\",\"color\":\"")
                    .append(IonRgbText.toHex(ionclient$mix(from, to, index, text.length()))).append("\"");
            if (bold) {
                out.append(",\"bold\":true");
            }
            out.append('}');
        }
        return out.toString();
    }

    @Unique
    private static int ionclient$mix(int from, int to, int step, int steps) {
        int rgb = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int a = from >> shift & 0xFF;
            int b = to >> shift & 0xFF;
            rgb |= (a + (b - a) * step / Math.max(1, steps - 1)) << shift;
        }
        return rgb;
    }

    /**
     * {@code IONCLIENT_AUTOTEST=feedback}: the beta feedback flow against the service named by
     * {@code -Dionclient.api} (a local Strapi with {@code DEV_FEEDBACK_GAME_OFFLINE=true}, and
     * {@code -Dionclient.feedback.offline=true} here): a comment about the block under the
     * crosshair, picking a slot in the inventory, a chat line's wording edit, the list.
     */
    @Unique
    private void ionclient$feedbackTest() {
        ionclient$glowTicks++;
        switch (ionclient$glowStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$glowTicks >= 80) {
                    launchIntegratedServer("ionclient-feedback", "ionclient-feedback",
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                    ionclient$glowStep(1);
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen == null && ionclient$glowTicks >= 60) {
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 20.0F;
                    for (String command : new String[]{
                            "/time set 6000", "/gamerule doDaylightCycle false", "/gamerule doMobSpawning false",
                            "/fill ~-2 ~ ~3 ~2 ~3 ~3 stonebrick", "/give @p diamond_sword 1",
                            "/scoreboard objectives add side dummy Bowbash", "/scoreboard objectives setdisplay sidebar side",
                            "/scoreboard players set Kills: side 3",
                            "/title @p subtitle {\"text\":\"Kampf beginnt in 3\"}", "/title @p title {\"text\":\"Runde 1\"}",
                            "/tellraw @p {\"text\":\"Du hast die Runde gewonnen! +25 Coins\",\"color\":\"gold\"}"}) {
                        thePlayer.sendChatMessage(command);
                    }
                    ionclient$glowStep(2);
                }
                break;
            case 2:
                if (ionclient$glowTicks >= 40) {
                    // Aim mode, as F7 in the world starts it: the crosshair picks. An action bar is up.
                    Minecraft.getMinecraft().ingameGUI.setRecordPlaying("\u00a7aKit: Shot Bow \u00b7 3 Pfeile", false);
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 20.0F;
                    Feedback.Draft draft = FeedbackGame.begin();
                    FeedbackTarget aim = FeedbackGame.crosshair();
                    if (aim != null) {
                        draft.toggle(aim);
                    }
                    FeedbackScreen.aimRequested = true;
                    ionclient$glowStep(20);
                }
                break;
            case 20:
                if (ionclient$glowTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-aiming.png");
                    displayGuiScreen(new FeedbackScreen(null, Feedback.draft()));
                    ionclient$glowStep(3);
                }
                break;
            case 3:
                if (ionclient$glowTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-composer.png");
                    Feedback.send(Feedback.draft(), "Autotest: this stone brick wall reads too dark", true, null, e -> ionclient$sent = e == null ? "ok" : e);
                    ionclient$glowStep(4);
                }
                break;
            case 4:
                if (ionclient$sent != null) {
                    IonClient.LOGGER.info("[autotest] first comment: {}", ionclient$sent);
                    ionclient$sent = null;
                    GuiInventory inventory = new GuiInventory(thePlayer);
                    displayGuiScreen(inventory);
                    Feedback.Draft draft = FeedbackGame.begin();
                    draft.toggle(FeedbackGame.slot(thePlayer.inventoryContainer.inventorySlots.get(36)));
                    Feedback.startPicking();
                    ionclient$glowStep(5);
                }
                break;
            case 5:
                if (ionclient$glowTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-picking.png");
                    Feedback.stopPicking();
                    displayGuiScreen(null);
                    ionclient$glowStep(6);
                }
                break;
            case 6:
                if (ionclient$glowTicks >= 10) {
                    Feedback.Draft draft = FeedbackGame.begin();
                    com.google.gson.JsonObject data = new com.google.gson.JsonObject();
                    data.addProperty("text", "Du hast die Runde gewonnen! +25 Coins");
                    draft.toggle(new FeedbackTarget(FeedbackTarget.CHAT, "Chat \"Du hast die Runde gewonnen! +25 Coins\"", data,
                            "Du hast die Runde gewonnen! +25 Coins", "chat:test"));
                    displayGuiScreen(new FeedbackScreen(new GuiChat(), draft).withWording());
                    ionclient$glowStep(7);
                }
                break;
            case 7:
                if (ionclient$glowTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-wording.png");
                    Feedback.send(Feedback.draft(), "", true, new String[]{"You won the round! +25 coins", "Runde gewonnen! +25 Coins"},
                            e -> ionclient$sent = e == null ? "ok" : e);
                    ionclient$glowStep(8);
                }
                break;
            case 8:
                if (ionclient$sent != null) {
                    IonClient.LOGGER.info("[autotest] wording edit: {}", ionclient$sent);
                    displayGuiScreen(new FeedbackListScreen(null));
                    ionclient$glowStep(9);
                }
                break;
            case 9:
                if (ionclient$glowTicks >= 80) {
                    ionclient$shoot("ionclient-feedback-list.png");
                    displayGuiScreen(null);
                    ionclient$glowStep(10);
                }
                break;
            case 10:
                if (ionclient$glowTicks >= 60) {
                    // The marks: the wall's tag and the note under the crosshair, the chat line's pen.
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 20.0F;
                    thePlayer.sendChatMessage("/tellraw @p {\"text\":\"Du hast die Runde gewonnen! +25 Coins\",\"color\":\"gold\"}");
                    ionclient$glowStep(11);
                }
                break;
            case 11:
                if (ionclient$glowTicks >= 40) {
                    ionclient$shoot("ionclient-feedback-markers.png");
                    thePlayer.rotationPitch = 0.0F;
                    thePlayer.setPosition(thePlayer.posX - 6, thePlayer.posY, thePlayer.posZ - 4);
                    ionclient$glowStep(12);
                }
                break;
            case 12:
                if (ionclient$glowTicks >= 30) {
                    ionclient$shoot("ionclient-feedback-tag.png");
                    ionclient$glowStep(13);
                }
                break;
            case 13:
                if (ionclient$glowTicks >= 5) {
                    ionclient$shoot("ionclient-feedback-chat.png");
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    shutdown();
                }
                break;
            default:
                break;
        }
    }

    @Unique
    private void ionclient$screenshotsTest() {
        ionclient$glowTicks++;
        switch (ionclient$glowStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$glowTicks >= 80) {
                    IonClient.LOGGER.info("[autotest] opening the screenshot viewer");
                    displayGuiScreen(new ScreenshotsScreen(currentScreen));
                    ionclient$glowStep(1);
                }
                break;
            case 1:
                if (currentScreen instanceof ScreenshotsScreen && ionclient$glowTicks >= 60) {
                    ionclient$shoot("ionclient-shots-list.png");
                    IonClient.LOGGER.info("[autotest] opening the newest screenshot: {}", ((ScreenshotsScreen) currentScreen).openNewest());
                    ionclient$glowStep(2);
                }
                break;
            case 2:
                if (currentScreen instanceof ScreenshotViewScreen && ionclient$glowTicks >= 40) {
                    ionclient$shoot("ionclient-shots-view.png");
                    ((ScreenshotViewScreen) currentScreen).copy();
                    ionclient$glowStep(3);
                }
                break;
            case 3:
                if (currentScreen instanceof ScreenshotViewScreen && ionclient$glowTicks >= 10) {
                    String result = ((ScreenshotViewScreen) currentScreen).copyResult();
                    if (result != null || ionclient$glowTicks > 400) {
                        IonClient.LOGGER.info("[autotest] copy: {}", result);
                        ionclient$shoot("ionclient-shots-copied.png");
                        ionclient$glowStep(4);
                    }
                }
                break;
            case 4:
                // Long enough to look at the clipboard from outside: under X11 it empties when the game goes.
                if (ionclient$glowTicks >= 80) {
                    IonClient.LOGGER.info("[autotest] opening a flat world for the pause menu's button");
                    launchIntegratedServer("ionclient-autotest-shots", "ionclient-autotest-shots",
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                    ionclient$glowStep(5);
                }
                break;
            case 5:
                // An unfocused window has the pause menu up by itself; either way it is opened afresh.
                if (thePlayer != null && (currentScreen == null || currentScreen instanceof GuiIngameMenu) && ionclient$glowTicks >= 60) {
                    displayGuiScreen(new GuiIngameMenu());
                    ionclient$glowStep(6);
                }
                break;
            default:
                if (currentScreen instanceof GuiIngameMenu && ionclient$glowTicks >= 20) {
                    ionclient$shoot("ionclient-shots-pause.png");
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    shutdown();
                }
                break;
        }
    }

    @Unique
    private void ionclient$glowStep(int step) {
        ionclient$glowStep = step;
        ionclient$glowTicks = 0;
    }

    @Unique
    private void ionclient$shoot(String name) {
        IonClient.LOGGER.info("[autotest] saving {}", name);
        ScreenShotHelper.saveScreenshot(mcDataDir, name, displayWidth, displayHeight, getFramebuffer());
    }
}
