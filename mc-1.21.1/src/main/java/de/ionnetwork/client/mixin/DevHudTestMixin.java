package de.ionnetwork.client.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonGameInfo;
import de.ionnetwork.client.IonGameProtocol;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.game.IonGame;
import de.ionnetwork.client.gui.IonSettingsScreen;
import de.ionnetwork.client.hud.HudEditorScreen;
import de.ionnetwork.client.hud.HudLayout;
import de.ionnetwork.client.hud.HudOption;
import de.ionnetwork.client.hud.HudPickerScreen;
import de.ionnetwork.client.hud.HudWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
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
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Development self-test for the HUD, gameplay and chat additions, inert unless
 * {@code IONCLIENT_AUTOTEST=widgets} is in the environment. It opens a flat world, gives the player
 * armor, a bow, effects and a sidebar, switches every widget on and saves
 * {@code screenshots/ionclient-hud-*.png}: the widgets, the layout editor, the sidebar moved to
 * the left and mirrored, the chat additions, ping numbers in the tab list, the zoom, Fullbright at
 * night, and the settings pages. It ends by putting the settings back to their defaults.
 */
@Mixin(Minecraft.class)
public abstract class DevHudTestMixin {

    @Shadow
    public Screen screen;

    @Shadow
    public LocalPlayer player;

    @Shadow
    @Final
    public Options options;

    @Shadow
    @Final
    public File gameDirectory;

    @Shadow
    public abstract void setScreen(Screen screen);

    @Shadow
    public abstract RenderTarget getMainRenderTarget();

    @Shadow
    public abstract void stop();

    @Unique
    private static final boolean ionclient$HUD_TEST = "widgets".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$hudStep;

    @Unique
    private int ionclient$hudTicks;

    @Inject(method = "tick", at = @At("TAIL"))
    private void ionclient$hudTest(CallbackInfo ci) {
        if (!ionclient$HUD_TEST) {
            return;
        }
        Minecraft mc = (Minecraft) (Object) this;
        ionclient$hudTicks++;
        // Unattended: a window that loses focus must not pause the game under the test's feet.
        options.pauseOnLostFocus = false;
        if (ionclient$hudStep == 1 && screen instanceof PauseScreen) {
            setScreen(null);
        }
        switch (ionclient$hudStep) {
            case 0 -> {
                if (screen instanceof TitleScreen && ionclient$hudTicks >= 80) {
                    ionclient$deleteWorld(new File(gameDirectory, "saves/ionclient-hudtest"));
                    GameRules rules = new GameRules();
                    rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                    rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                    rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                    LevelSettings settings = new LevelSettings("ionclient-hudtest", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                            rules, WorldDataConfiguration.DEFAULT);
                    mc.createWorldOpenFlows().createFreshLevel("ionclient-hudtest", settings, new WorldOptions(0L, false, false),
                            registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                                    .createWorldDimensions(),
                            screen);
                    ionclient$next();
                }
            }
            case 1 -> {
                if (player != null && screen == null && ionclient$hudTicks >= 60) {
                    player.setYRot(0.0F);
                    player.setXRot(8.0F);
                    mc.getTutorial().setStep(TutorialSteps.NONE);
                    for (String command : new String[]{"time set 6000",
                            "item replace entity @p armor.head with diamond_helmet",
                            "item replace entity @p armor.chest with iron_chestplate[damage=200]",
                            "item replace entity @p armor.legs with iron_leggings",
                            "item replace entity @p armor.feet with golden_boots[damage=85]",
                            "item replace entity @p hotbar.0 with bow", "give @p arrow 37",
                            "effect give @p speed 300 1", "effect give @p strength 90 0",
                            "scoreboard objectives add ion dummy {\"text\":\"ION Network\",\"color\":\"aqua\",\"bold\":true}",
                            "scoreboard objectives setdisplay sidebar ion", "scoreboard objectives setdisplay list ion",
                            "scoreboard players set Kills ion 7", "scoreboard players set Deaths ion 2",
                            "scoreboard players set Coins ion 1250", "scoreboard players set ion-network.de ion 0"}) {
                        player.connection.sendCommand(command);
                    }
                    // What a Bedwars round would say on the game channel.
                    long now = System.currentTimeMillis();
                    IonGameInfo.handle(IonGameProtocol.timer("gold", "Gold", 24000, 60000, false), now);
                    IonGameInfo.handle(IonGameProtocol.timer("diamond", "Diamond", 70000, 90000, false), now);
                    IonGameInfo.handle(IonGameProtocol.resources(Arrays.asList("minecraft:arrow", "minecraft:iron_ingot", "minecraft:gold_ingot")), now);
                    HudLayout.setOption(HudWidget.EVENTS, HudOption.EVENTS_SHOWN, 1);
                    // Clear of the chat the commands above fill.
                    HudLayout.drop(HudWidget.EVENTS, 130, 6, 70, 19, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    HudLayout.drop(HudWidget.RESOURCES, 130, 36, 40, 48, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
                    for (HudWidget widget : HudWidget.values()) {
                        HudLayout.setOn(widget, true);
                    }
                    ionclient$next();
                }
            }
            case 2 -> {
                if (ionclient$hudTicks >= 40) {
                    player.getInventory().selected = 0;
                    ionclient$shoot("ionclient-hud-widgets.png");
                    setScreen(new HudEditorScreen(null));
                    ionclient$next();
                }
            }
            case 3 -> {
                if (ionclient$hudTicks == 10) {
                    ionclient$shoot("ionclient-hud-editor.png");
                    HudLayout.setOption(HudWidget.FPS, HudOption.STYLE, 1);
                    HudLayout.setOption(HudWidget.FPS, HudOption.BACKGROUND, 1);
                    HudLayout.setOption(HudWidget.KEYSTROKES, HudOption.MOUSE, 2);
                    HudLayout.setOption(HudWidget.POTIONS, HudOption.EFFECT_STYLE, 1);
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DIRECTION, 1);
                    ((HudEditorScreen) mc.screen).select(HudWidget.ARMOR);
                } else if (ionclient$hudTicks == 20) {
                    ionclient$shoot("ionclient-hud-panel.png");
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DURABILITY, 3);
                } else if (ionclient$hudTicks == 30) {
                    ionclient$shoot("ionclient-hud-panel-no-durability.png");
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DURABILITY, 2);
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DIRECTION, 0);
                    // One larger (150%), one smaller (50%), and the sidebar, which has a home of its own.
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.SIZE, 2);
                    HudLayout.setOption(HudWidget.COORDS, HudOption.SIZE, 4);
                    HudLayout.setOption(HudWidget.SIDEBAR, HudOption.SIZE, 2);
                } else if (ionclient$hudTicks == 40) {
                    ionclient$shoot("ionclient-hud-panel-bar.png");
                    for (HudWidget widget : HudWidget.values()) {
                        HudLayout.setOn(widget, false);
                    }
                    setScreen(new HudPickerScreen((HudEditorScreen) mc.screen));
                } else if (ionclient$hudTicks >= 50) {
                    ionclient$shoot("ionclient-hud-picker.png");
                    HudLayout.resetOptions();
                    for (HudWidget widget : HudWidget.values()) {
                        HudLayout.setOn(widget, true);
                    }
                    setScreen(null);
                    // As a drag to the left edge would leave it, then mirrored for that side.
                    int width = mc.getWindow().getGuiScaledWidth();
                    int height = mc.getWindow().getGuiScaledHeight();
                    HudLayout.drop(HudWidget.SIDEBAR, 2, 150, 90, 46, width, height);
                    HudLayout.drop(HudWidget.KEYSTROKES, width - 60, height - 72, 58, 70, width, height);
                    IonSettings.setSidebarMirrored(true);
                    ionclient$next();
                }
            }
            case 4 -> {
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-sidebar-mirrored.png");
                    IonSettings.setHideScoreNumbers(true);
                    ionclient$next();
                }
            }
            case 5 -> {
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-sidebar-no-numbers.png");
                    IonSettings.setHideScoreNumbers(false);
                    IonSettings.setSidebarMirrored(false);
                    HudLayout.resetPositions();
                    IonSettings.setChatTimestamps(true);
                    IonSettings.setChatStacking(true);
                    IonSettings.setChatMention(IonSettings.MENTION_SOUND);
                    IonSettings.setTabPing(true);
                    for (String command : new String[]{"say gg", "say gg", "say gg", "say well played " + player.getGameProfile().getName() + "!"}) {
                        player.connection.sendCommand(command);
                    }
                    ionclient$next();
                }
            }
            case 6 -> {
                if (ionclient$hudTicks >= 20) {
                    setScreen(new ChatScreen(""));
                    ionclient$next();
                }
            }
            case 7 -> {
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-chat.png");
                    setScreen(null);
                    options.keyPlayerList.setDown(true);
                    ionclient$next();
                }
            }
            case 8 -> {
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-tab.png");
                    options.keyPlayerList.setDown(false);
                    player.connection.sendCommand("setblock ~ ~ ~12 diamond_block");
                    player.setXRot(20.0F);
                    IonGame.ZOOM.setDown(true);
                    ionclient$next();
                }
            }
            case 9 -> {
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-zoom.png");
                    IonGame.ZOOM.setDown(false);
                    player.connection.sendCommand("time set 18000");
                    ionclient$next();
                }
            }
            case 10 -> {
                if (ionclient$hudTicks >= 30) {
                    ionclient$shoot("ionclient-hud-night.png");
                    IonSettings.setFullbright(true);
                    ionclient$next();
                }
            }
            case 11 -> {
                if (ionclient$hudTicks >= 20) {
                    ionclient$shoot("ionclient-hud-fullbright.png");
                    IonSettings.setFullbright(false);
                    setScreen(new IonSettingsScreen(null));
                    ionclient$next();
                }
            }
            case 12, 13, 14, 15 -> {
                if (ionclient$hudTicks >= 10) {
                    String[] pages = {null, IonSettingsMenu.PAGE_GAMEPLAY, IonSettingsMenu.PAGE_CHAT, IonSettingsMenu.PAGE_GAME_MODES};
                    int shown = ionclient$hudStep - 12;
                    ionclient$shoot("ionclient-hud-settings-" + (pages[shown] == null ? "main" : pages[shown]) + ".png");
                    setScreen(shown + 1 < pages.length ? new IonSettingsScreen(null, pages[shown + 1]) : null);
                    ionclient$next();
                }
            }
            case 16 -> {
                if (ionclient$hudTicks == 1) {
                    // The rest of a Bowbash round, which needs the hearts and the bar of survival.
                    HudLayout.resetPositions();
                    player.connection.sendCommand("gamemode survival");
                    player.connection.sendCommand("xp set @p 12 levels");
                    player.connection.sendCommand("xp set @p 9 points");
                } else if (ionclient$hudTicks == 30) {
                    long now = System.currentTimeMillis();
                    IonGameInfo.handle(IonGameProtocol.stats(5, 0, 40, 17, 412, 3), now);
                    IonGameInfo.handle(IonGameProtocol.kit(8, 8, false), now);
                    IonGameInfo.handle(IonGameProtocol.hit(412, true), now);
                    IonGameInfo.handle(IonGameProtocol.damage(60), now);
                } else if (ionclient$hudTicks == 34) {
                    ionclient$shoot("ionclient-hud-round.png");
                } else if (ionclient$hudTicks == 60) {
                    long now = System.currentTimeMillis();
                    IonGameInfo.handle(IonGameProtocol.stats(5, 1, 41, 18, 412, 0), now);
                    IonGameInfo.handle(IonGameProtocol.kit(3, 8, true), now);
                    IonGameInfo.handle(IonGameProtocol.hit(125, false), now);
                    IonGameInfo.handle(IonGameProtocol.damage(200), now);
                } else if (ionclient$hudTicks == 64) {
                    ionclient$shoot("ionclient-hud-round-deathmatch.png");
                    IonGameInfo.clear();
                } else if (ionclient$hudTicks >= 70) {
                    ionclient$shoot("ionclient-hud-round-over.png");
                    ionclient$next();
                }
            }
            case 17 -> {
                if (ionclient$hudTicks >= 5) {
                    ionclient$restoreDefaults();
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
    private void ionclient$restoreDefaults() {
        for (HudWidget widget : HudWidget.values()) {
            HudLayout.setOn(widget, false);
        }
        HudLayout.resetPositions();
        HudLayout.resetOptions();
        IonSettings.setChatTimestamps(false);
        IonSettings.setChatStacking(false);
        IonSettings.setChatMention(IonSettings.MENTION_OFF);
        IonSettings.setTabPing(false);
        try {
            IonSettings.save();
        } catch (IOException e) {
            IonClient.LOGGER.warn("Could not save the ION Client settings", e);
        }
    }

    @Unique
    private void ionclient$next() {
        ionclient$hudStep++;
        ionclient$hudTicks = 0;
    }

    @Unique
    private void ionclient$deleteWorld(File dir) {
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
        IonClient.LOGGER.info("[autotest] saving {}", name);
        Screenshot.grab(gameDirectory, name, getMainRenderTarget(), message -> IonClient.LOGGER.info("[autotest] {}", message.getString()));
    }
}
