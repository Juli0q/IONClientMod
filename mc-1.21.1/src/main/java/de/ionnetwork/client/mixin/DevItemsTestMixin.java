package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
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
 * Development self-test for Item Physics, inert unless {@code IONCLIENT_AUTOTEST=items} is in the
 * environment. It opens a flat world, drops single items, stacks and a heap on one spot, and saves
 * {@code screenshots/ionclient-items-*.png}: in the air, at rest, and the same without Item Physics.
 */
@Mixin(Minecraft.class)
public abstract class DevItemsTestMixin {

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
    private static final boolean ionclient$ITEMS_TEST = "items".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final String[] ionclient$ITEMS = {
            "summon item ~3.6 ~2.5 ~3 {Item:{id:\"minecraft:diamond_sword\",count:1},PickupDelay:32767}",
            "summon item ~2.8 ~2.5 ~3 {Item:{id:\"minecraft:iron_ingot\",count:64},PickupDelay:32767}",
            "summon item ~2.0 ~2.5 ~3 {Item:{id:\"minecraft:stone\",count:1},PickupDelay:32767}",
            "summon item ~1.2 ~2.5 ~3 {Item:{id:\"minecraft:grass_block\",count:20},PickupDelay:32767}",
            "summon item ~0.4 ~2.5 ~3 {Item:{id:\"minecraft:cobblestone\",count:64},PickupDelay:32767}",
            "summon item ~-0.4 ~2.5 ~3 {Item:{id:\"minecraft:stone_slab\",count:33},PickupDelay:32767}",
            "summon item ~-1.2 ~2.5 ~3 {Item:{id:\"minecraft:chest\",count:1},PickupDelay:32767}",
            "summon item ~-2.0 ~2.5 ~3 {Item:{id:\"minecraft:torch\",count:16},PickupDelay:32767}",
            "summon item ~-2.8 ~2.5 ~3 {Item:{id:\"minecraft:trident\",count:1},PickupDelay:32767}",
            "summon item ~-3.6 ~2.5 ~3 {Item:{id:\"minecraft:shield\",count:1},PickupDelay:32767}",
            "summon item ~ ~1.5 ~2 {Item:{id:\"minecraft:iron_helmet\",count:1},PickupDelay:32767}",
            "summon item ~ ~1.5 ~2 {Item:{id:\"minecraft:iron_chestplate\",count:1},PickupDelay:32767}",
            "summon item ~ ~1.5 ~2 {Item:{id:\"minecraft:bow\",count:1},PickupDelay:32767}",
            "summon item ~ ~1.5 ~2 {Item:{id:\"minecraft:golden_apple\",count:1},PickupDelay:32767}",
            "summon item ~ ~1.5 ~2 {Item:{id:\"minecraft:diamond\",count:1},PickupDelay:32767}"};

    @Unique
    private int ionclient$itemsStep;

    @Unique
    private int ionclient$itemsTicks;

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$itemsTest(CallbackInfo ci) {
        if (!ionclient$ITEMS_TEST) {
            return;
        }
        Minecraft mc = (Minecraft) (Object) this;
        ionclient$itemsTicks++;
        // Unattended: a window that loses focus must not pause the game under the test's feet.
        options.pauseOnLostFocus = false;
        if (ionclient$itemsStep >= 1 && screen instanceof PauseScreen) {
            setScreen(null);
        }
        switch (ionclient$itemsStep) {
            case 0 -> {
                if (screen instanceof TitleScreen && ionclient$itemsTicks >= 80) {
                    ionclient$deleteWorld(new File(gameDirectory, "saves/ionclient-items"));
                    GameRules rules = new GameRules();
                    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                    LevelSettings settings = new LevelSettings("ionclient-items", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                            true, rules, WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("ionclient-items", settings, new WorldOptions(0L, false, false),
                            registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                                    .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                            screen);
                    ionclient$next();
                }
            }
            case 1 -> {
                if (player != null && screen == null && ionclient$itemsTicks >= 60) {
                    mc.getTutorial().setStep(TutorialSteps.NONE);
                    options.setCameraType(CameraType.FIRST_PERSON);
                    ionclient$look(0.0F, 40.0F);
                    IonVisuals.setItemPhysics(true);
                    for (String command : new String[]{"time set 6000", "weather clear", "kill @e[type=!player]"}) {
                        player.connection.sendCommand(command);
                    }
                    ionclient$next();
                }
            }
            case 2 -> {
                if (ionclient$itemsTicks >= 40) {
                    for (String command : ionclient$ITEMS) {
                        player.connection.sendCommand(command);
                    }
                    ionclient$next();
                }
            }
            case 3 -> {
                if (ionclient$itemsTicks >= 8) {
                    ionclient$shoot("falling");
                    ionclient$next();
                }
            }
            case 4 -> {
                if (ionclient$itemsTicks >= 100) {
                    ionclient$shoot("resting");
                    IonVisuals.setItemPhysics(false);
                    ionclient$next();
                }
            }
            case 5 -> {
                if (ionclient$itemsTicks >= 10) {
                    ionclient$shoot("off");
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
        ionclient$itemsStep++;
        ionclient$itemsTicks = 0;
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
        IonClient.LOGGER.info("[autotest] saving ionclient-items-{}.png", name);
        Screenshot.grab(gameDirectory, "ionclient-items-" + name + ".png", getMainRenderTarget(),
                message -> IonClient.LOGGER.info("[autotest] {}", message.getString()));
    }
}
