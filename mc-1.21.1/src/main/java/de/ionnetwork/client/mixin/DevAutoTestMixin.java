package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.gui.IonSettingsScreen;
import de.ionnetwork.client.screenshots.ScreenshotViewScreen;
import de.ionnetwork.client.screenshots.ScreenshotsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Development self-test, inert unless {@code IONCLIENT_AUTOTEST=1} is in the environment (or
 * {@code -Dionclient.autotest=true} is passed): once the title screen is up it opens the
 * multiplayer screen, waits for the ping, saves {@code screenshots/ionclient-autotest.png}, then
 * shows Options and the ION Client settings ({@code ionclient-autotest-options.png},
 * {@code ionclient-autotest-settings.png}, and scrolled to its end
 * {@code ionclient-autotest-settings-scrolled.png}) and quits. Used to eyeball the pinned entry and
 * the settings without a person at the keyboard.
 *
 * <p>{@code IONCLIENT_AUTOTEST=capes} opens a flat creative world and saves
 * {@code ionclient-autotest-cape.png}, the player from behind, and
 * {@code ionclient-autotest-cape-elytra.png}, the same wearing an elytra. The dev session is offline
 * and has no cape anywhere, so name a real account with {@code IONCLIENT_DEV_UUID} and
 * {@code IONCLIENT_DEV_NAME}.
 *
 * <p>Panorama capture, inert unless {@code IONCLIENT_PANORAMA=1} is set or a file named
 * {@code ionclient-panorama} exists in the game directory (handy under a launcher): pressing F6
 * in-world turns the camera through the six title-screen cubemap faces, starting from the current
 * view direction, and saves them as {@code panoramas/<time>/panorama_0..5.png}. Works with Iris
 * shaders, so the menu background can show the lobby shaded.
 */
@Mixin(Minecraft.class)
public abstract class DevAutoTestMixin {

    @Shadow
    public Screen screen;

    @Shadow
    public abstract void setScreen(Screen screen);

    @Shadow
    public abstract RenderTarget getMainRenderTarget();

    @Shadow
    public abstract void stop();

    @Shadow
    public File gameDirectory;

    @Shadow
    public LocalPlayer player;

    @Shadow
    public abstract Window getWindow();

    @Shadow
    @Final
    public Options options;

    @Unique
    private static final boolean ionclient$ENABLED = "1".equals(System.getenv("IONCLIENT_AUTOTEST")) || Boolean.getBoolean("ionclient.autotest");

    @Unique
    private int ionclient$ticksOnScreen;

    @Unique
    private static final boolean ionclient$FEEDBACK_TEST = "feedback".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final boolean ionclient$CAPES_TEST = "capes".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final boolean ionclient$SHOTS_TEST = "screenshots".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static volatile String ionclient$sent;

    @Unique
    private int ionclient$step;

    @Unique
    private int ionclient$stepTicks;

    @Unique
    private Screen ionclient$chat;

    @Unique
    private int ionclient$ticksOnTitle;

    @Unique
    private boolean ionclient$opened;

    @Unique
    private static final int ionclient$PANORAMA_SIZE = 1024;

    /** Ticks to hold each face before grabbing it, so shader TAA and exposure settle. */
    @Unique
    private static final int ionclient$PANORAMA_SETTLE_TICKS = 20;

    @Unique
    private Boolean ionclient$panorama;

    @Unique
    private boolean ionclient$panoramaKeyDown;

    /** Face being captured, or -1 while idle. */
    @Unique
    private int ionclient$face = -1;

    @Unique
    private int ionclient$faceTicks;

    @Unique
    private float ionclient$baseYaw;

    @Unique
    private File ionclient$panoramaDir;

    @Unique
    private boolean ionclient$savedHideGui;

    @Unique
    private int ionclient$savedFov;

    @Unique
    private double ionclient$savedFovEffect;

    @Unique
    private boolean ionclient$savedBob;

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$capturePanorama(CallbackInfo ci) {
        if (ionclient$panorama == null) {
            ionclient$panorama = "1".equals(System.getenv("IONCLIENT_PANORAMA")) || new File(gameDirectory, "ionclient-panorama").exists();
        }
        if (!ionclient$panorama) {
            return;
        }
        if (ionclient$face >= 0) {
            ionclient$stepPanorama();
            return;
        }
        boolean down = InputConstants.isKeyDown(getWindow().getWindow(), GLFW.GLFW_KEY_F6);
        boolean pressed = down && !ionclient$panoramaKeyDown;
        ionclient$panoramaKeyDown = down;
        if (pressed && player != null && screen == null) {
            ionclient$startPanorama();
        }
    }

    /**
     * Captures from the normal frame rather than vanilla's offscreen panorama pass, which Sodium
     * and Iris shaders leave empty: the camera is turned through the six cube faces with a 90°
     * FOV and the centered square of each frame becomes one face.
     */
    @Unique
    private void ionclient$startPanorama() {
        ionclient$panoramaDir = new File(gameDirectory, "panoramas/" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")));
        ionclient$panoramaDir.mkdirs();
        ionclient$savedHideGui = options.hideGui;
        ionclient$savedFov = options.fov().get();
        ionclient$savedFovEffect = options.fovEffectScale().get();
        ionclient$savedBob = options.bobView().get();
        options.hideGui = true;
        options.fov().set(90);
        options.fovEffectScale().set(0.0);
        options.bobView().set(false);
        ionclient$baseYaw = player.getYRot();
        ionclient$face = 0;
        ionclient$faceTicks = 0;
        IonClient.LOGGER.info("[panorama] capturing into {}", ionclient$panoramaDir);
        ionclient$aimAtFace();
    }

    @Unique
    private void ionclient$stepPanorama() {
        if (player == null) {
            ionclient$finishPanorama("Panorama aborted");
            return;
        }
        // Re-aim every tick so a stray mouse nudge cannot skew a face.
        ionclient$aimAtFace();
        if (++ionclient$faceTicks < ionclient$PANORAMA_SETTLE_TICKS) {
            return;
        }
        RenderTarget frame = getMainRenderTarget();
        try (NativeImage full = Screenshot.takeScreenshot(frame);
             NativeImage face = new NativeImage(ionclient$PANORAMA_SIZE, ionclient$PANORAMA_SIZE, false)) {
            // FOV is vertical, so the centered height-sized square spans exactly 90° each way.
            int side = Math.min(full.getWidth(), full.getHeight());
            full.resizeSubRectTo((full.getWidth() - side) / 2, (full.getHeight() - side) / 2, side, side, face);
            face.writeToFile(new File(ionclient$panoramaDir, "panorama_" + ionclient$face + ".png"));
        } catch (Exception e) {
            IonClient.LOGGER.error("[panorama] failed to save face {}", ionclient$face, e);
            ionclient$finishPanorama("Panorama failed, see the log");
            return;
        }
        ionclient$faceTicks = 0;
        if (++ionclient$face == 6) {
            ionclient$finishPanorama("Panorama saved to panoramas/" + ionclient$panoramaDir.getName());
        } else {
            ionclient$aimAtFace();
        }
    }

    /** Same face order as vanilla: front, right, back, left, up, down. */
    @Unique
    private void ionclient$aimAtFace() {
        float yaw = ionclient$baseYaw + switch (ionclient$face) {
            case 1 -> 90.0F;
            case 2 -> 180.0F;
            case 3 -> -90.0F;
            default -> 0.0F;
        };
        float pitch = ionclient$face == 4 ? -90.0F : ionclient$face == 5 ? 90.0F : 0.0F;
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
    }

    @Unique
    private void ionclient$finishPanorama(String message) {
        ionclient$face = -1;
        options.hideGui = ionclient$savedHideGui;
        options.fov().set(ionclient$savedFov);
        options.fovEffectScale().set(ionclient$savedFovEffect);
        options.bobView().set(ionclient$savedBob);
        IonClient.LOGGER.info("[panorama] {}", message);
        if (player != null) {
            player.setYRot(ionclient$baseYaw);
            player.setXRot(0.0F);
            player.displayClientMessage(Component.literal(message), false);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$autoTest(CallbackInfo ci) {
        if (ionclient$FEEDBACK_TEST) {
            ionclient$feedbackTest();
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
            if (screen instanceof TitleScreen && ++ionclient$ticksOnTitle == 80) {
                IonClient.LOGGER.info("[autotest] saving title screenshot, opening the multiplayer screen");
                ionclient$checkHelloCodec();
                Screenshot.grab(gameDirectory, "ionclient-autotest-title.png", getMainRenderTarget(), message -> IonClient.LOGGER.info("[autotest] {}", message.getString()));
                ionclient$opened = true;
                setScreen(new JoinMultiplayerScreen(screen));
            }
            return;
        }
        if (screen instanceof JoinMultiplayerScreen && ++ionclient$ticksOnScreen == 120) {
            ionclient$shoot("ionclient-autotest.png");
            setScreen(new OptionsScreen(new TitleScreen(), options));
            ionclient$ticksOnScreen = 0;
        } else if (screen instanceof OptionsScreen && ++ionclient$ticksOnScreen == 20) {
            ionclient$shoot("ionclient-autotest-options.png");
            setScreen(new IonSettingsScreen(screen));
            ionclient$ticksOnScreen = 0;
        } else if (screen instanceof IonSettingsScreen settings) {
            ionclient$ticksOnScreen++;
            if (ionclient$ticksOnScreen == 20) {
                ionclient$shoot("ionclient-autotest-settings.png");
                settings.scrollTo(Integer.MAX_VALUE);
            } else if (ionclient$ticksOnScreen == 30) {
                ionclient$shoot("ionclient-autotest-settings-scrolled.png");
                IonClient.LOGGER.info("[autotest] done, quitting");
                stop();
            }
        }
    }

    @Unique
    private void ionclient$capesTest() {
        Minecraft mc = (Minecraft) (Object) this;
        ionclient$stepTicks++;
        // Unattended: a window that loses focus must not pause the game under the test's feet.
        options.pauseOnLostFocus = false;
        if (ionclient$step >= 1 && screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
            setScreen(null);
        }
        switch (ionclient$step) {
            case 0 -> {
                if (screen instanceof TitleScreen && ionclient$stepTicks >= 80) {
                    ionclient$deleteWorld(new File(gameDirectory, "saves/ionclient-capes"));
                    net.minecraft.world.level.GameRules rules = new net.minecraft.world.level.GameRules();
                    rules.getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, null);
                    rules.getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    rules.getRule(net.minecraft.world.level.GameRules.RULE_WEATHER_CYCLE).set(false, null);
                    net.minecraft.world.level.LevelSettings settings = new net.minecraft.world.level.LevelSettings("ionclient-capes",
                            net.minecraft.world.level.GameType.CREATIVE, false, net.minecraft.world.Difficulty.PEACEFUL, true, rules,
                            net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("ionclient-capes", settings,
                            new net.minecraft.world.level.levelgen.WorldOptions(0L, false, false),
                            registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                                    .getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(),
                            screen);
                    ionclient$next(1);
                }
            }
            case 1 -> {
                if (player != null && screen == null && ionclient$stepTicks >= 60) {
                    player.setYRot(0.0F);
                    player.setXRot(8.0F);
                    mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                    options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    player.connection.sendCommand("time set 6000");
                    ionclient$next(2);
                }
            }
            case 2 -> {
                // Long enough for the lookup to come back and the cape to settle on the player's back.
                if (ionclient$stepTicks >= 120) {
                    ionclient$shoot("ionclient-autotest-cape.png");
                    player.connection.sendCommand("item replace entity @p armor.chest with elytra");
                    ionclient$next(3);
                }
            }
            case 3 -> {
                if (ionclient$stepTicks >= 40) {
                    ionclient$shoot("ionclient-autotest-cape-elytra.png");
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    stop();
                }
            }
            default -> {
            }
        }
    }

    /**
     * {@code IONCLIENT_AUTOTEST=feedback}: the beta feedback flow against the service named by
     * {@code -Dionclient.api} (a local Strapi with {@code DEV_FEEDBACK_GAME_OFFLINE=true}, and
     * {@code -Dionclient.feedback.offline=true} here), the same steps as 1.8.9's: aiming at a wall
     * and a comment about it, picking a slot in the inventory, a chat line's wording edit (the line
     * found under a point in the open chat, as a click would), the pause menu's button, the list
     * and one comment opened, then the settings.
     */
    @Unique
    private void ionclient$feedbackTest() {
        Minecraft mc = (Minecraft) (Object) this;
        ionclient$stepTicks++;
        // Unattended: a window that loses focus must not pause the game under the test's feet.
        options.pauseOnLostFocus = false;
        if (ionclient$step == 1 && screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
            setScreen(null);
        }
        switch (ionclient$step) {
            case 0 -> {
                if (screen instanceof TitleScreen && ionclient$stepTicks >= 80) {
                    ionclient$deleteWorld(new File(gameDirectory, "saves/ionclient-feedback"));
                    net.minecraft.world.level.GameRules rules = new net.minecraft.world.level.GameRules();
                    rules.getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, null);
                    rules.getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    rules.getRule(net.minecraft.world.level.GameRules.RULE_WEATHER_CYCLE).set(false, null);
                    net.minecraft.world.level.LevelSettings settings = new net.minecraft.world.level.LevelSettings("ionclient-feedback",
                            net.minecraft.world.level.GameType.CREATIVE, false, net.minecraft.world.Difficulty.PEACEFUL, true, rules,
                            net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("ionclient-feedback", settings,
                            new net.minecraft.world.level.levelgen.WorldOptions(0L, false, false),
                            registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
                                    .getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(),
                            screen);
                    ionclient$next(1);
                }
            }
            case 1 -> {
                if (player != null && screen == null && ionclient$stepTicks >= 60) {
                    player.setYRot(0.0F);
                    player.setXRot(20.0F);
                    // The movement hints would cover the picking banner in the screenshots.
                    mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
                    // Survival, or the inventory opens as the creative one and the picked slot is not on it.
                    for (String command : new String[]{"gamemode survival",
                            "time set 6000", "fill ~-2 ~ ~3 ~2 ~3 ~3 stone_bricks", "give @p diamond_sword 1",
                            "scoreboard objectives add side dummy \"Bowbash\"", "scoreboard objectives setdisplay sidebar side",
                            "scoreboard players set Kills: side 3",
                            "title @p subtitle {\"text\":\"Kampf beginnt in 3\"}", "title @p title {\"text\":\"Runde 1\"}",
                            "tellraw @p {\"text\":\"Diese Nachricht ist absichtlich so lang, dass sie im Chat über mehrere Zeilen umbricht, damit die ganze Nachricht gewählt wird.\",\"color\":\"aqua\"}",
                            "tellraw @p {\"text\":\"Du hast die Runde gewonnen! +25 Coins\",\"color\":\"gold\"}"}) {
                        player.connection.sendCommand(command);
                    }
                    ionclient$next(2);
                }
            }
            case 2 -> {
                if (ionclient$stepTicks >= 40) {
                    player.setYRot(0.0F);
                    player.setXRot(20.0F);
                    // Aim mode, as F7 in the world starts it: a click on the wall picks it. An action bar is up.
                    mc.gui.setOverlayMessage(Component.literal("§aKit: Shot Bow · 3 Pfeile"), false);
                    de.ionnetwork.client.feedback.FeedbackClient.startAiming();
                    de.ionnetwork.client.feedback.FeedbackTarget aim = de.ionnetwork.client.feedback.FeedbackGame.crosshair();
                    if (aim != null) {
                        de.ionnetwork.client.feedback.Feedback.draft().toggle(aim);
                    }
                    ionclient$next(20);
                }
            }
            case 20 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-aiming.png");
                    de.ionnetwork.client.feedback.FeedbackClient.write();
                    ionclient$next(3);
                }
            }
            case 3 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-composer.png");
                    de.ionnetwork.client.feedback.Feedback.send(de.ionnetwork.client.feedback.Feedback.draft(),
                            "Autotest (1.21.1): this stone brick wall reads too dark", true, null, e -> ionclient$sent = e == null ? "ok" : e);
                    ionclient$next(4);
                }
            }
            case 4 -> {
                if (ionclient$sent != null) {
                    IonClient.LOGGER.info("[autotest] first comment: {}", ionclient$sent);
                    ionclient$sent = null;
                    setScreen(null);
                    net.minecraft.client.gui.screens.inventory.InventoryScreen inventory = new net.minecraft.client.gui.screens.inventory.InventoryScreen(player);
                    setScreen(inventory);
                    de.ionnetwork.client.feedback.Feedback.Draft draft = de.ionnetwork.client.feedback.FeedbackGame.begin();
                    draft.toggle(de.ionnetwork.client.feedback.FeedbackGame.slot(inventory, player.inventoryMenu.slots.get(36)));
                    de.ionnetwork.client.feedback.Feedback.startPicking();
                    ionclient$next(5);
                }
            }
            case 5 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-picking.png");
                    // Sent, so the slot's mark can be checked later.
                    de.ionnetwork.client.feedback.Feedback.send(de.ionnetwork.client.feedback.Feedback.draft(), "Autotest (1.21.1): this hotbar slot", false, null,
                            e -> IonClient.LOGGER.info("[autotest] slot comment: {}", e == null ? "ok" : e));
                    de.ionnetwork.client.feedback.Feedback.stopPicking();
                    setScreen(null);
                    ionclient$next(6);
                }
            }
            case 6 -> {
                if (ionclient$stepTicks >= 10) {
                    ionclient$chat = new net.minecraft.client.gui.screens.ChatScreen("");
                    setScreen(ionclient$chat);
                    ionclient$next(7);
                }
            }
            case 7 -> {
                if (ionclient$stepTicks >= 10) {
                    // Walk up the open chat from its bottom line, as a click on each line would pick it.
                    de.ionnetwork.client.feedback.FeedbackTarget won = null;
                    String wrapped = null;
                    int bottom = ionclient$chat.height - 44;
                    for (int y = bottom; y > bottom - 200; y -= 3) {
                        de.ionnetwork.client.feedback.FeedbackTarget t = de.ionnetwork.client.feedback.FeedbackGame.underMouse(ionclient$chat, 10, y);
                        if (!de.ionnetwork.client.feedback.FeedbackTarget.CHAT.equals(t.kind)) {
                            continue;
                        }
                        if (won == null && t.plainText.contains("gewonnen")) {
                            won = t;
                        }
                        if (t.plainText.contains("absichtlich")) {
                            wrapped = t.plainText;
                        }
                    }
                    IonClient.LOGGER.info("[autotest] chat pick: {}", won == null ? "NOT FOUND" : won.label + " " + won.data);
                    IonClient.LOGGER.info("[autotest] wrapped chat pick (whole message expected): {}", wrapped);
                    de.ionnetwork.client.feedback.Feedback.Draft draft = de.ionnetwork.client.feedback.FeedbackGame.begin();
                    if (won == null) {
                        com.google.gson.JsonObject data = new com.google.gson.JsonObject();
                        data.addProperty("text", "Du hast die Runde gewonnen! +25 Coins");
                        won = new de.ionnetwork.client.feedback.FeedbackTarget(de.ionnetwork.client.feedback.FeedbackTarget.CHAT,
                                "Chat \"Du hast die Runde gewonnen! +25 Coins\"", data, "Du hast die Runde gewonnen! +25 Coins", "chat:test");
                    }
                    draft.toggle(won);
                    setScreen(new de.ionnetwork.client.feedback.FeedbackScreen(ionclient$chat, draft).withWording());
                    ionclient$next(8);
                }
            }
            case 8 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-wording.png");
                    de.ionnetwork.client.feedback.Feedback.send(de.ionnetwork.client.feedback.Feedback.draft(), "", true,
                            new String[]{"You won the round! +25 coins", "Runde gewonnen! +25 Coins"}, e -> ionclient$sent = e == null ? "ok" : e);
                    ionclient$next(9);
                }
            }
            case 9 -> {
                if (ionclient$sent != null) {
                    IonClient.LOGGER.info("[autotest] wording edit: {}", ionclient$sent);
                    ionclient$sent = null;
                    setScreen(new net.minecraft.client.gui.screens.PauseScreen(true));
                    ionclient$next(10);
                }
            }
            case 10 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-pause.png");
                    de.ionnetwork.client.feedback.FeedbackTarget button = de.ionnetwork.client.feedback.FeedbackGame.underMouse(screen, 10, screen.height - 14);
                    IonClient.LOGGER.info("[autotest] pause menu pick: {}", button.label);
                    setScreen(new de.ionnetwork.client.feedback.FeedbackListScreen(screen));
                    ionclient$next(11);
                }
            }
            case 11 -> {
                if (ionclient$stepTicks >= 80) {
                    ionclient$shoot("ionclient-feedback-list.png");
                    ((de.ionnetwork.client.feedback.FeedbackListScreen) screen).openRow(0);
                    ionclient$next(12);
                }
            }
            case 12 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-detail.png");
                    setScreen(null);
                    ionclient$next(30);
                }
            }
            case 30 -> {
                if (ionclient$stepTicks >= 40) {
                    // The marks: the wall's tag and the note under the crosshair, the chat line's pen.
                    de.ionnetwork.client.feedback.Feedback.refreshMarkers();
                    player.setYRot(0.0F);
                    player.setXRot(20.0F);
                    player.connection.sendCommand("tellraw @p {\"text\":\"Du hast die Runde gewonnen! +25 Coins\",\"color\":\"gold\"}");
                    ionclient$next(31);
                }
            }
            case 31 -> {
                if (ionclient$stepTicks >= 40) {
                    ionclient$shoot("ionclient-feedback-markers.png");
                    java.util.List<de.ionnetwork.client.feedback.FeedbackMarkers.Marker> marked = de.ionnetwork.client.feedback.FeedbackMarks.underCrosshair();
                    IonClient.LOGGER.info("[autotest] markers: {} in all, {} under the crosshair{}", de.ionnetwork.client.feedback.FeedbackMarkers.all().size(),
                            marked.size(), marked.isEmpty() ? "" : " (" + marked.get(0).headline(60) + ")");
                    // F7 on the marked wall, as a press would come in: the list opens on its comment.
                    de.ionnetwork.client.feedback.FeedbackClient.onKey(getWindow().getWindow(), GLFW.GLFW_KEY_F7, 0, GLFW.GLFW_PRESS);
                    IonClient.LOGGER.info("[autotest] F7 on the mark opened {}", screen == null ? "nothing" : screen.getClass().getSimpleName());
                    ionclient$next(32);
                }
            }
            case 32 -> {
                if (ionclient$stepTicks >= 40) {
                    ionclient$shoot("ionclient-feedback-open.png");
                    setScreen(null);
                    // Back and to the side, so the tag is seen as a tag.
                    player.setXRot(0.0F);
                    player.setPos(player.getX() - 6, player.getY(), player.getZ() - 4);
                    ionclient$next(33);
                }
            }
            case 33 -> {
                if (ionclient$stepTicks >= 30) {
                    ionclient$shoot("ionclient-feedback-tag.png");
                    setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(player));
                    ionclient$next(34);
                }
            }
            case 34 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-slotmark.png");
                    setScreen(null);
                    ionclient$next(13);
                }
            }
            case 13 -> {
                if (ionclient$stepTicks >= 40) {
                    ionclient$shoot("ionclient-feedback-chat.png");
                    setScreen(new IonSettingsScreen(null));
                    ionclient$next(14);
                }
            }
            case 14 -> {
                if (ionclient$stepTicks >= 20) {
                    ionclient$shoot("ionclient-feedback-settings.png");
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    stop();
                }
            }
            default -> {
            }
        }
    }

    /**
     * {@code IONCLIENT_AUTOTEST=screenshots}: the screenshot viewer from the title screen, then the
     * newest screenshot in the full view and a copy of it to the clipboard, saving
     * {@code ionclient-shots-list.png}, {@code ionclient-shots-view.png} and
     * {@code ionclient-shots-copied.png} and logging how the copy went.
     */
    @Unique
    private void ionclient$screenshotsTest() {
        ionclient$stepTicks++;
        switch (ionclient$step) {
            case 0:
                if (screen instanceof TitleScreen && ionclient$stepTicks >= 80) {
                    IonClient.LOGGER.info("[autotest] opening the screenshot viewer");
                    setScreen(new ScreenshotsScreen(screen));
                    ionclient$next(1);
                }
                break;
            case 1:
                if (screen instanceof ScreenshotsScreen list && ionclient$stepTicks >= 60) {
                    ionclient$shoot("ionclient-shots-list.png");
                    IonClient.LOGGER.info("[autotest] opening the newest screenshot: {}", list.openNewest());
                    ionclient$next(2);
                }
                break;
            case 2:
                if (screen instanceof ScreenshotViewScreen view && ionclient$stepTicks >= 40) {
                    ionclient$shoot("ionclient-shots-view.png");
                    view.copy();
                    ionclient$next(3);
                }
                break;
            case 3:
                if (screen instanceof ScreenshotViewScreen view && ionclient$stepTicks >= 10) {
                    String result = view.copyResult();
                    if (result != null || ionclient$stepTicks > 400) {
                        IonClient.LOGGER.info("[autotest] copy: {}", result);
                        ionclient$shoot("ionclient-shots-copied.png");
                        ionclient$next(4);
                    }
                }
                break;
            default:
                // Long enough to look at the clipboard from outside: under X11 it empties when the game goes.
                if (ionclient$stepTicks >= 80) {
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    stop();
                }
                break;
        }
    }

    @Unique
    private void ionclient$next(int step) {
        ionclient$step = step;
        ionclient$stepTicks = 0;
    }

    @Unique
    private static void ionclient$deleteWorld(File dir) {
        if (!dir.exists()) {
            return;
        }
        try (java.util.stream.Stream<java.nio.file.Path> paths = java.nio.file.Files.walk(dir.toPath())) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (java.io.IOException e) {
            IonClient.LOGGER.warn("[autotest] could not delete {}", dir, e);
        }
    }

    @Unique
    private void ionclient$shoot(String name) {
        IonClient.LOGGER.info("[autotest] saving {}", name);
        Screenshot.grab(gameDirectory, name, getMainRenderTarget(), message -> IonClient.LOGGER.info("[autotest] {}", message.getString()));
    }

    /**
     * The hello can only be sent if {@code DiscardedPayloadMixin} made the packet codec accept it, and a
     * failure there would throw on every join, so the codec is exercised here, without a server.
     */
    @Unique
    private static void ionclient$checkHelloCodec() {
        try {
            net.minecraft.network.FriendlyByteBuf buf = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket.STREAM_CODEC.encode(buf,
                    new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                            de.ionnetwork.client.net.IonHelloPayload.of(IonClient.VERSION)));
            int written = buf.readableBytes();
            net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket decoded =
                    net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket.STREAM_CODEC.decode(buf);
            IonClient.LOGGER.info("[autotest] hello codec round-trip: {} bytes, decoded as {} with {} payload bytes", written,
                    decoded.payload().type().id(),
                    decoded.payload() instanceof de.ionnetwork.client.net.IonHelloPayload hello ? hello.bytes().length : -1);
        } catch (Throwable t) {
            IonClient.LOGGER.error("[autotest] hello codec round-trip FAILED", t);
        }
    }
}
