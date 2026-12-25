package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonGameInfo;
import de.ionnetwork.client.IonGameProtocol;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonSettingsScreen;
import de.ionnetwork.client.hud.HudEditorScreen;
import de.ionnetwork.client.hud.HudLayout;
import de.ionnetwork.client.hud.HudOption;
import de.ionnetwork.client.hud.HudPickerScreen;
import de.ionnetwork.client.hud.HudWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;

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
    public EntityPlayerSP thePlayer;

    @Shadow
    public abstract void displayGuiScreen(GuiScreen screen);

    @Shadow
    public abstract Framebuffer getFramebuffer();

    @Shadow
    public abstract void shutdown();

    @Shadow
    public abstract void launchIntegratedServer(String folderName, String worldName, WorldSettings settings);

    @Unique
    private static final boolean ionclient$WIDGET_TEST = "widgets".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$widgetStep;

    @Unique
    private int ionclient$widgetTicks;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void ionclient$widgetTest(CallbackInfo ci) {
        if (!ionclient$WIDGET_TEST) {
            return;
        }
        ionclient$widgetTicks++;
        switch (ionclient$widgetStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$widgetTicks >= 80) {
                    launchIntegratedServer("ionclient-hudtest", "ionclient-hudtest",
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                    ionclient$widgetNext();
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen == null && ionclient$widgetTicks >= 60) {
                    gameSettings.thirdPersonView = 0;
                    thePlayer.rotationYaw = 0.0F;
                    thePlayer.rotationPitch = 8.0F;
                    for (String command : new String[]{
                            "/time set 6000", "/gamerule doDaylightCycle false", "/gamerule doMobSpawning false", "/kill @e[type=!Player]",
                            "/replaceitem entity @p slot.armor.head minecraft:diamond_helmet",
                            "/replaceitem entity @p slot.armor.chest minecraft:iron_chestplate 1 200",
                            "/replaceitem entity @p slot.armor.legs minecraft:iron_leggings",
                            "/replaceitem entity @p slot.armor.feet minecraft:golden_boots 1 85",
                            "/replaceitem entity @p slot.hotbar.0 minecraft:bow", "/give @p minecraft:arrow 37",
                            "/effect @p minecraft:speed 300 1", "/effect @p minecraft:strength 90 0",
                            "/scoreboard objectives add ion dummy ION Network",
                            "/scoreboard objectives setdisplay sidebar ion", "/scoreboard objectives setdisplay list ion",
                            "/scoreboard players set Kills ion 7", "/scoreboard players set Deaths ion 2",
                            "/scoreboard players set Coins ion 1250", "/scoreboard players set ion-network.de ion 0"}) {
                        thePlayer.sendChatMessage(command);
                    }
                    // What a Bedwars round would say on the game channel.
                    long now = System.currentTimeMillis();
                    IonGameInfo.handle(IonGameProtocol.timer("gold", "Gold", 24000, 60000, false), now);
                    IonGameInfo.handle(IonGameProtocol.timer("diamond", "Diamond", 70000, 90000, false), now);
                    IonGameInfo.handle(IonGameProtocol.resources(Arrays.asList("minecraft:arrow", "minecraft:iron_ingot", "minecraft:gold_ingot")), now);
                    HudLayout.setOption(HudWidget.EVENTS, HudOption.EVENTS_SHOWN, 3);
                    // Clear of the chat the commands above fill.
                    ScaledResolution resolution = new ScaledResolution((Minecraft) (Object) this);
                    HudLayout.drop(HudWidget.EVENTS, 130, 6, 70, 19, resolution.getScaledWidth(), resolution.getScaledHeight());
                    HudLayout.drop(HudWidget.RESOURCES, 130, 36, 40, 48, resolution.getScaledWidth(), resolution.getScaledHeight());
                    for (HudWidget widget : HudWidget.values()) {
                        HudLayout.setOn(widget, true);
                    }
                    IonSettings.setToggleSprint(true);
                    ionclient$widgetNext();
                }
                break;
            case 2:
                if (ionclient$widgetTicks >= 40) {
                    thePlayer.inventory.currentItem = 0;
                    ionclient$widgetShoot("ionclient-hud-widgets.png");
                    displayGuiScreen(new HudEditorScreen(null));
                    ionclient$widgetNext();
                }
                break;
            case 3:
                if (ionclient$widgetTicks == 10) {
                    ionclient$widgetShoot("ionclient-hud-editor.png");
                    HudLayout.setOption(HudWidget.FPS, HudOption.STYLE, 1);
                    HudLayout.setOption(HudWidget.FPS, HudOption.BACKGROUND, 1);
                    HudLayout.setOption(HudWidget.KEYSTROKES, HudOption.MOUSE, 2);
                    HudLayout.setOption(HudWidget.POTIONS, HudOption.EFFECT_STYLE, 1);
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DIRECTION, 1);
                    ((HudEditorScreen) currentScreen).select(HudWidget.ARMOR);
                } else if (ionclient$widgetTicks == 20) {
                    ionclient$widgetShoot("ionclient-hud-panel.png");
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DURABILITY, 3);
                } else if (ionclient$widgetTicks == 30) {
                    ionclient$widgetShoot("ionclient-hud-panel-no-durability.png");
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DURABILITY, 2);
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.DIRECTION, 0);
                    // One larger (150%), one smaller (50%), and the sidebar, which has a home of its own.
                    HudLayout.setOption(HudWidget.ARMOR, HudOption.SIZE, 2);
                    HudLayout.setOption(HudWidget.COORDS, HudOption.SIZE, 4);
                    HudLayout.setOption(HudWidget.SIDEBAR, HudOption.SIZE, 2);
                } else if (ionclient$widgetTicks == 40) {
                    ionclient$widgetShoot("ionclient-hud-panel-bar.png");
                    for (HudWidget widget : HudWidget.values()) {
                        HudLayout.setOn(widget, false);
                    }
                    displayGuiScreen(new HudPickerScreen((HudEditorScreen) currentScreen));
                } else if (ionclient$widgetTicks >= 50) {
                    ionclient$widgetShoot("ionclient-hud-picker.png");
                    HudLayout.resetOptions();
                    for (HudWidget widget : HudWidget.values()) {
                        HudLayout.setOn(widget, true);
                    }
                    displayGuiScreen(null);
                    // As a drag to the left edge would leave it, then mirrored for that side.
                    ScaledResolution resolution = new ScaledResolution((Minecraft) (Object) this);
                    HudLayout.drop(HudWidget.SIDEBAR, 2, 150, 90, 46, resolution.getScaledWidth(), resolution.getScaledHeight());
                    HudLayout.drop(HudWidget.KEYSTROKES, resolution.getScaledWidth() - 60, resolution.getScaledHeight() - 72, 58, 70,
                            resolution.getScaledWidth(), resolution.getScaledHeight());
                    IonSettings.setSidebarMirrored(true);
                    ionclient$widgetNext();
                }
                break;
            case 4:
                if (ionclient$widgetTicks >= 10) {
                    ionclient$widgetShoot("ionclient-hud-sidebar-mirrored.png");
                    IonSettings.setHideScoreNumbers(true);
                    ionclient$widgetNext();
                }
                break;
            case 5:
                if (ionclient$widgetTicks >= 10) {
                    ionclient$widgetShoot("ionclient-hud-sidebar-no-numbers.png");
                    IonSettings.setHideScoreNumbers(false);
                    IonSettings.setSidebarMirrored(false);
                    HudLayout.resetPositions();
                    IonSettings.setChatTimestamps(true);
                    IonSettings.setChatStacking(true);
                    IonSettings.setChatMention(IonSettings.MENTION_SOUND);
                    IonSettings.setTabPing(true);
                    for (String command : new String[]{"/say gg", "/say gg", "/say gg", "/say well played " + thePlayer.getName() + "!"}) {
                        thePlayer.sendChatMessage(command);
                    }
                    ionclient$widgetNext();
                }
                break;
            case 6:
                if (ionclient$widgetTicks >= 20) {
                    displayGuiScreen(new GuiChat());
                    ionclient$widgetNext();
                }
                break;
            case 7:
                if (ionclient$widgetTicks >= 10) {
                    ionclient$widgetShoot("ionclient-hud-chat.png");
                    displayGuiScreen(null);
                    KeyBinding.setKeyBindState(gameSettings.keyBindPlayerList.getKeyCode(), true);
                    ionclient$widgetNext();
                }
                break;
            case 8:
                if (ionclient$widgetTicks >= 10) {
                    ionclient$widgetShoot("ionclient-hud-tab.png");
                    KeyBinding.setKeyBindState(gameSettings.keyBindPlayerList.getKeyCode(), false);
                    thePlayer.sendChatMessage("/setblock ~ ~ ~12 minecraft:diamond_block");
                    thePlayer.rotationPitch = 20.0F;
                    KeyBinding.setKeyBindState(Keyboard.KEY_C, true);
                    ionclient$widgetNext();
                }
                break;
            case 9:
                if (ionclient$widgetTicks >= 10) {
                    ionclient$widgetShoot("ionclient-hud-zoom.png");
                    KeyBinding.setKeyBindState(Keyboard.KEY_C, false);
                    thePlayer.sendChatMessage("/time set 18000");
                    ionclient$widgetNext();
                }
                break;
            case 10:
                if (ionclient$widgetTicks >= 30) {
                    ionclient$widgetShoot("ionclient-hud-night.png");
                    IonSettings.setFullbright(true);
                    ionclient$widgetNext();
                }
                break;
            case 11:
                if (ionclient$widgetTicks >= 20) {
                    ionclient$widgetShoot("ionclient-hud-fullbright.png");
                    IonSettings.setFullbright(false);
                    displayGuiScreen(new IonSettingsScreen(null));
                    ionclient$widgetNext();
                }
                break;
            case 12:
            case 13:
            case 14:
            case 15:
                if (ionclient$widgetTicks >= 10) {
                    String[] pages = {null, IonSettingsMenu.PAGE_GAMEPLAY, IonSettingsMenu.PAGE_CHAT, IonSettingsMenu.PAGE_GAME_MODES};
                    int shown = ionclient$widgetStep - 12;
                    ionclient$widgetShoot("ionclient-hud-settings-" + (pages[shown] == null ? "main" : pages[shown]) + ".png");
                    displayGuiScreen(shown + 1 < pages.length ? new IonSettingsScreen(null, pages[shown + 1]) : null);
                    ionclient$widgetNext();
                }
                break;
            case 16:
                if (ionclient$widgetTicks == 1) {
                    // The rest of a Bowbash round, which needs the hearts and the bar of survival.
                    HudLayout.resetPositions();
                    thePlayer.sendChatMessage("/gamemode 0");
                    thePlayer.sendChatMessage("/xp 12L");
                    thePlayer.sendChatMessage("/xp 9");
                } else if (ionclient$widgetTicks == 30) {
                    long now = System.currentTimeMillis();
                    IonGameInfo.handle(IonGameProtocol.stats(5, 0, 40, 17, 412, 3), now);
                    IonGameInfo.handle(IonGameProtocol.kit(8, 8, false), now);
                    IonGameInfo.handle(IonGameProtocol.hit(412, true), now);
                    IonGameInfo.handle(IonGameProtocol.damage(60), now);
                } else if (ionclient$widgetTicks == 34) {
                    ionclient$widgetShoot("ionclient-hud-round.png");
                } else if (ionclient$widgetTicks == 60) {
                    long now = System.currentTimeMillis();
                    IonGameInfo.handle(IonGameProtocol.stats(5, 1, 41, 18, 412, 0), now);
                    IonGameInfo.handle(IonGameProtocol.kit(3, 8, true), now);
                    IonGameInfo.handle(IonGameProtocol.hit(125, false), now);
                    IonGameInfo.handle(IonGameProtocol.damage(200), now);
                } else if (ionclient$widgetTicks == 64) {
                    ionclient$widgetShoot("ionclient-hud-round-deathmatch.png");
                    IonGameInfo.clear();
                } else if (ionclient$widgetTicks >= 70) {
                    ionclient$widgetShoot("ionclient-hud-round-over.png");
                    ionclient$widgetNext();
                }
                break;
            case 17:
                if (ionclient$widgetTicks >= 5) {
                    ionclient$widgetRestoreDefaults();
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    shutdown();
                    ionclient$widgetNext();
                }
                break;
            default:
                break;
        }
    }

    @Unique
    private void ionclient$widgetRestoreDefaults() {
        for (HudWidget widget : HudWidget.values()) {
            HudLayout.setOn(widget, false);
        }
        HudLayout.resetPositions();
        HudLayout.resetOptions();
        IonSettings.setToggleSprint(false);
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
    private void ionclient$widgetNext() {
        ionclient$widgetStep++;
        ionclient$widgetTicks = 0;
    }

    @Unique
    private void ionclient$widgetShoot(String name) {
        IonClient.LOGGER.info("[autotest] saving {}", name);
        ScreenShotHelper.saveScreenshot(mcDataDir, name, displayWidth, displayHeight, getFramebuffer());
    }
}
