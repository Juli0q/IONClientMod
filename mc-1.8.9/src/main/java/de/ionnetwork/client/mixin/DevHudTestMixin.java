package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.gui.IonSettingsScreen;
import de.ionnetwork.client.hud.HudEditorScreen;
import de.ionnetwork.client.hud.HudLayout;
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

/**
 * Development self-test for the HUD, gameplay and chat additions, inert unless
 * {@code IONCLIENT_AUTOTEST=hud} is in the environment. It opens a flat world, gives the player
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
    private static final boolean ionclient$HUD_TEST = "hud".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$hudStep;

    @Unique
    private int ionclient$hudTicks;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void ionclient$hudTest(CallbackInfo ci) {
        if (!ionclient$HUD_TEST) {
            return;
        }
        ionclient$hudTicks++;
        switch (ionclient$hudStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$hudTicks >= 80) {
                    launchIntegratedServer("ionclient-hudtest", "ionclient-hudtest",
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT).enableCommands());
                    ionclient$next();
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen == null && ionclient$hudTicks >= 60) {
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
                            "/scoreboard objectives add ion dummy \u00a7b\u00a7lION Network",
                            "/scoreboard objectives setdisplay sidebar ion", "/scoreboard objectives setdisplay list ion",
                            "/scoreboard players set \u00a7fKills ion 7", "/scoreboard players set \u00a7fDeaths ion 2",
                            "/scoreboard players set \u00a7eCoins ion 1250", "/scoreboard players set \u00a77ion-network.de ion 0"}) {
                        thePlayer.sendChatMessage(command);
                    }
                    for (HudWidget widget : HudWidget.values()) {
                        HudLayout.setOn(widget, true);
                    }
                    IonSettings.setToggleSprint(true);
                    ionclient$next();
                }
                break;
            case 2:
                if (ionclient$hudTicks >= 40) {
                    thePlayer.inventory.currentItem = 0;
                    ionclient$shoot("ionclient-hud-widgets.png");
                    displayGuiScreen(new HudEditorScreen(null));
                    ionclient$next();
                }
                break;
            case 3:
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-editor.png");
                    displayGuiScreen(null);
                    // As a drag to the left edge would leave it, then mirrored for that side.
                    ScaledResolution resolution = new ScaledResolution((Minecraft) (Object) this);
                    HudLayout.drop(HudWidget.SIDEBAR, 2, 150, 90, 46, resolution.getScaledWidth(), resolution.getScaledHeight());
                    HudLayout.drop(HudWidget.KEYSTROKES, resolution.getScaledWidth() - 60, resolution.getScaledHeight() - 72, 58, 70,
                            resolution.getScaledWidth(), resolution.getScaledHeight());
                    IonSettings.setSidebarMirrored(true);
                    ionclient$next();
                }
                break;
            case 4:
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-sidebar-mirrored.png");
                    IonSettings.setHideScoreNumbers(true);
                    ionclient$next();
                }
                break;
            case 5:
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-sidebar-no-numbers.png");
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
                    ionclient$next();
                }
                break;
            case 6:
                if (ionclient$hudTicks >= 20) {
                    displayGuiScreen(new GuiChat());
                    ionclient$next();
                }
                break;
            case 7:
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-chat.png");
                    displayGuiScreen(null);
                    KeyBinding.setKeyBindState(gameSettings.keyBindPlayerList.getKeyCode(), true);
                    ionclient$next();
                }
                break;
            case 8:
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-tab.png");
                    KeyBinding.setKeyBindState(gameSettings.keyBindPlayerList.getKeyCode(), false);
                    thePlayer.sendChatMessage("/setblock ~ ~ ~12 minecraft:diamond_block");
                    thePlayer.rotationPitch = 20.0F;
                    KeyBinding.setKeyBindState(Keyboard.KEY_C, true);
                    ionclient$next();
                }
                break;
            case 9:
                if (ionclient$hudTicks >= 10) {
                    ionclient$shoot("ionclient-hud-zoom.png");
                    KeyBinding.setKeyBindState(Keyboard.KEY_C, false);
                    thePlayer.sendChatMessage("/time set 18000");
                    ionclient$next();
                }
                break;
            case 10:
                if (ionclient$hudTicks >= 30) {
                    ionclient$shoot("ionclient-hud-night.png");
                    IonSettings.setFullbright(true);
                    ionclient$next();
                }
                break;
            case 11:
                if (ionclient$hudTicks >= 20) {
                    ionclient$shoot("ionclient-hud-fullbright.png");
                    IonSettings.setFullbright(false);
                    displayGuiScreen(new IonSettingsScreen(null));
                    ionclient$next();
                }
                break;
            case 12:
            case 13:
            case 14:
            case 15:
                if (ionclient$hudTicks >= 10) {
                    String[] pages = {null, IonSettingsMenu.PAGE_HUD, IonSettingsMenu.PAGE_GAMEPLAY, IonSettingsMenu.PAGE_CHAT};
                    int shown = ionclient$hudStep - 12;
                    ionclient$shoot("ionclient-hud-settings-" + (pages[shown] == null ? "main" : pages[shown]) + ".png");
                    displayGuiScreen(shown + 1 < pages.length ? new IonSettingsScreen(null, pages[shown + 1]) : null);
                    ionclient$next();
                }
                break;
            case 16:
                if (ionclient$hudTicks >= 5) {
                    ionclient$restoreDefaults();
                    IonClient.LOGGER.info("[autotest] done, quitting");
                    shutdown();
                    ionclient$next();
                }
                break;
            default:
                break;
        }
    }

    @Unique
    private void ionclient$restoreDefaults() {
        for (HudWidget widget : HudWidget.values()) {
            HudLayout.setOn(widget, false);
        }
        HudLayout.resetPositions();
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
    private void ionclient$next() {
        ionclient$hudStep++;
        ionclient$hudTicks = 0;
    }

    @Unique
    private void ionclient$shoot(String name) {
        IonClient.LOGGER.info("[autotest] saving {}", name);
        ScreenShotHelper.saveScreenshot(mcDataDir, name, displayWidth, displayHeight, getFramebuffer());
    }
}
