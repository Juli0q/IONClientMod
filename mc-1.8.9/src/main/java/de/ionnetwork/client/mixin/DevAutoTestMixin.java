package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import de.ionnetwork.client.feedback.Feedback;
import de.ionnetwork.client.feedback.FeedbackGame;
import de.ionnetwork.client.feedback.FeedbackListScreen;
import de.ionnetwork.client.feedback.FeedbackScreen;
import de.ionnetwork.client.feedback.FeedbackTarget;
import net.minecraft.client.gui.GuiChat;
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
    private static final boolean ionclient$FEEDBACK_TEST = "feedback".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final boolean ionclient$CAPES_TEST = "capes".equals(System.getenv("IONCLIENT_AUTOTEST"));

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
        if (ionclient$GLOW_TEST) {
            ionclient$glowTest();
            return;
        }
        if (ionclient$FEEDBACK_TEST) {
            ionclient$feedbackTest();
            return;
        }
        if (ionclient$CAPES_TEST) {
            ionclient$capesTest();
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
