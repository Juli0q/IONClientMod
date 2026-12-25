package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.game.IonVisuals;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Development self-test for the Visuals page, inert unless {@code IONCLIENT_AUTOTEST=visuals} is in
 * the environment. It opens a flat world and saves {@code screenshots/ionclient-visuals-*.png}, each
 * option next to the game without it: the sky at sunset and at night, rain and the same moment with
 * Clear weather, the own name tag in third person (and none on the inventory's player), the fire
 * overlay and Low Fire, view bobbing and Minimal Bobbing, and the settings page. It ends by putting
 * the options back.
 */
@Mixin(Minecraft.class)
public abstract class DevVisualsTestMixin {

    @Shadow
    public Screen screen;

    @Shadow
    public File gameDirectory;

    @Shadow
    public LocalPlayer player;

    @Shadow
    public ClientLevel level;

    @Shadow
    @Final
    public Options options;

    @Shadow
    public abstract void setScreen(Screen screen);

    @Shadow
    public abstract RenderTarget getMainRenderTarget();

    @Shadow
    public abstract void stop();

    @Unique
    private static final boolean ionclient$VISUALS_TEST = "visuals".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$visualsStep;

    @Unique
    private int ionclient$visualsTicks;

    /** What the test keeps up tick after tick, as the game would undo it: 1 fire, 2 a walking sway. */
    @Unique
    private int ionclient$visualsHold;

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$visualsTest(CallbackInfo ci) {
        if (!ionclient$VISUALS_TEST) {
            return;
        }
        Minecraft mc = (Minecraft) (Object) this;
        ionclient$visualsTicks++;
        // Unattended: a window that loses focus must not pause the game under the test's feet.
        options.pauseOnLostFocus = false;
        if (ionclient$visualsStep >= 1 && screen instanceof PauseScreen) {
            setScreen(null);
        }
        if (player != null) {
            if (ionclient$visualsHold == 1) {
                player.setRemainingFireTicks(20);
            } else if (ionclient$visualsHold == 2) {
                player.bob = 1.0F;
                player.oBob = 1.0F;
                player.walkDist = 0.5F;
                player.walkDistO = 0.5F;
            }
        }
        switch (ionclient$visualsStep) {
            case 0 -> {
                if (screen instanceof TitleScreen && ionclient$visualsTicks >= 80) {
                    ionclient$deleteWorld(new File(gameDirectory, "saves/ionclient-visuals"));
                    GameRules rules = new GameRules();
                    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                    LevelSettings settings = new LevelSettings("ionclient-visuals", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                            true, rules, WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("ionclient-visuals", settings, new WorldOptions(0L, false, false),
                            registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                            screen);
                    ionclient$next();
                }
            }
            case 1 -> {
                if (player != null && screen == null && ionclient$visualsTicks >= 60) {
                    mc.getTutorial().setStep(TutorialSteps.NONE);
                    options.setCameraType(CameraType.FIRST_PERSON);
                    options.bobView().set(true);
                    ionclient$look(90.0F, -10.0F);
                    for (String command : new String[]{"gamemode survival", "time set 6000", "weather clear",
                            "fill ~-4 ~ ~5 ~4 ~3 ~5 bookshelf", "give @p diamond_sword 1"}) {
                        player.connection.sendCommand(command);
                    }
                    ionclient$next();
                }
            }
            case 2 -> {
                if (ionclient$visualsTicks >= 40) {
                    ionclient$shoot("day");
                    IonVisuals.setTime(IonVisuals.TIME_SUNSET);
                    ionclient$next();
                }
            }
            case 3 -> {
                if (ionclient$visualsTicks >= 20) {
                    ionclient$shoot("sunset");
                    IonClient.LOGGER.info("[autotest] sunset: time of day {}", level.getTimeOfDay(1.0F));
                    IonVisuals.setTime(IonVisuals.TIME_NIGHT);
                    ionclient$next();
                }
            }
            case 4 -> {
                if (ionclient$visualsTicks >= 20) {
                    ionclient$shoot("night");
                    IonVisuals.setTime(IonVisuals.TIME_SERVER);
                    player.connection.sendCommand("weather rain");
                    ionclient$next();
                }
            }
            case 5 -> {
                if (ionclient$visualsTicks >= 160) {
                    ionclient$shoot("rain");
                    IonClient.LOGGER.info("[autotest] server clock again: day time {}", level.getDayTime());
                    IonVisuals.setClearWeather(true);
                    ionclient$next();
                }
            }
            case 6 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("rain-cleared");
                    IonClient.LOGGER.info("[autotest] clear weather: rain drawn at {}, isRaining still {}",
                            level.getRainLevel(1.0F), level.isRaining());
                    IonVisuals.setClearWeather(false);
                    player.connection.sendCommand("weather clear");
                    ionclient$look(0.0F, 10.0F);
                    options.setCameraType(CameraType.THIRD_PERSON_BACK);
                    ionclient$next();
                }
            }
            case 7 -> {
                if (ionclient$visualsTicks >= 120) {
                    ionclient$shoot("third-person");
                    IonVisuals.setOwnNameTag(true);
                    ionclient$next();
                }
            }
            case 8 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("third-person-name-tag");
                    setScreen(new InventoryScreen(player));
                    ionclient$next();
                }
            }
            case 9 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("third-person-inventory");
                    setScreen(null);
                    options.setCameraType(CameraType.FIRST_PERSON);
                    IonVisuals.setOwnNameTag(false);
                    ionclient$visualsHold = 1;
                    ionclient$next();
                }
            }
            case 10 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("fire");
                    IonVisuals.setLowFire(true);
                    ionclient$next();
                }
            }
            case 11 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("fire-low");
                    IonVisuals.setLowFire(false);
                    ionclient$visualsHold = 0;
                    ionclient$next();
                }
            }
            case 12 -> {
                if (ionclient$visualsTicks >= 20) {
                    ionclient$shoot("standing");
                    ionclient$visualsHold = 2;
                    ionclient$next();
                }
            }
            case 13 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("bobbing");
                    IonVisuals.setMinimalBobbing(true);
                    ionclient$next();
                }
            }
            case 14 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("bobbing-minimal");
                    IonVisuals.setMinimalBobbing(false);
                    ionclient$visualsHold = 0;
                    setScreen(new IonSettingsScreen(null));
                    ionclient$next();
                }
            }
            case 15 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("settings-main");
                    setScreen(new IonSettingsScreen(null, IonSettingsMenu.PAGE_VISUALS));
                    ionclient$next();
                }
            }
            case 16 -> {
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("settings");
                    setScreen(null);
                    try {
                        IonSettings.save();
                    } catch (IOException e) {
                        IonClient.LOGGER.warn("Could not save the ION Client settings", e);
                    }
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    stop();
                    ionclient$next();
                }
            }
            default -> {
            }
        }
    }

    @Unique
    private void ionclient$look(float yaw, float pitch) {
        player.setYRot(yaw);
        player.yRotO = yaw;
        player.setXRot(pitch);
        player.xRotO = pitch;
    }

    @Unique
    private void ionclient$next() {
        ionclient$visualsStep++;
        ionclient$visualsTicks = 0;
    }

    @Unique
    private static void ionclient$deleteWorld(File dir) {
        if (!dir.exists()) {
            return;
        }
        try (Stream<Path> paths = Files.walk(dir.toPath())) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException e) {
            IonClient.LOGGER.warn("[autotest] could not delete {}", dir, e);
        }
    }

    @Unique
    private void ionclient$shoot(String name) {
        IonClient.LOGGER.info("[autotest] saving ionclient-visuals-{}.png", name);
        Screenshot.grab(gameDirectory, "ionclient-visuals-" + name + ".png", getMainRenderTarget(),
                message -> IonClient.LOGGER.info("[autotest] {}", message.getString()));
    }
}
