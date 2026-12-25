package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import de.ionnetwork.client.IonSettingsMenu;
import de.ionnetwork.client.game.IonVisuals;
import de.ionnetwork.client.gui.IonSettingsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.io.IOException;

/**
 * Development self-test for the Visuals page, inert unless {@code IONCLIENT_AUTOTEST=visuals} is in
 * the environment. It opens a flat world and saves {@code screenshots/ionclient-visuals-*.png}, each
 * option next to the game without it: the inventory and the pause menu with Menu Blur (and the chat,
 * which stays sharp), the sky at sunset and at night, rain and the same moment with Clear weather,
 * the own name tag in third person (and none on the inventory's player), the fire overlay and Low
 * Fire, the hurt camera and Damage Tilt off, a speed effect with and without Dynamic FOV, view
 * bobbing and Minimal Bobbing, and the settings page. It ends by putting the options back.
 */
@Mixin(Minecraft.class)
public abstract class DevVisualsTestMixin {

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
    public WorldClient theWorld;

    @Shadow
    public abstract void displayGuiScreen(GuiScreen screen);

    @Shadow
    public abstract Framebuffer getFramebuffer();

    @Shadow
    public abstract void shutdown();

    @Shadow
    public abstract void launchIntegratedServer(String folderName, String worldName, WorldSettings settings);

    @Unique
    private static final boolean ionclient$VISUALS_TEST = "visuals".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private int ionclient$visualsStep;

    @Unique
    private int ionclient$visualsTicks;

    /** What the test keeps up tick after tick, as the game would undo it: 1 fire, 2 a hit, 3 a walking sway. */
    @Unique
    private int ionclient$visualsHold;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void ionclient$visualsTest(CallbackInfo ci) {
        if (!ionclient$VISUALS_TEST) {
            return;
        }
        ionclient$visualsTicks++;
        // Unattended: a window that loses focus must not pause the game under the test's feet.
        gameSettings.pauseOnLostFocus = false;
        if (thePlayer != null) {
            if (ionclient$visualsHold == 1) {
                thePlayer.setFire(1);
            } else if (ionclient$visualsHold == 2) {
                thePlayer.hurtTime = 8;
                thePlayer.maxHurtTime = 10;
                thePlayer.attackedAtYaw = 0.0F;
            } else if (ionclient$visualsHold == 3) {
                thePlayer.cameraYaw = 1.0F;
                thePlayer.prevCameraYaw = 1.0F;
                thePlayer.distanceWalkedModified = 0.5F;
                thePlayer.prevDistanceWalkedModified = 0.5F;
            }
        }
        switch (ionclient$visualsStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$visualsTicks >= 80) {
                    launchIntegratedServer("ionclient-visualstest", "ionclient-visualstest",
                            new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT).enableCommands());
                    ionclient$next();
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen == null && ionclient$visualsTicks >= 60) {
                    gameSettings.thirdPersonView = 0;
                    gameSettings.viewBobbing = true;
                    ionclient$look(0.0F, 5.0F);
                    for (String command : new String[]{
                            "/time set 6000", "/gamerule doDaylightCycle false", "/gamerule doMobSpawning false",
                            "/weather clear", "/kill @e[type=!Player]", "/effect @p clear",
                            "/fill ~-4 ~ ~5 ~4 ~3 ~5 minecraft:bookshelf", "/setblock ~ ~ ~3 minecraft:diamond_block",
                            "/replaceitem entity @p slot.hotbar.0 minecraft:diamond_sword"}) {
                        thePlayer.sendChatMessage(command);
                    }
                    thePlayer.inventory.currentItem = 0;
                    IonVisuals.setMenuBlur(false);
                    ionclient$next();
                }
                break;
            case 2:
                if (ionclient$visualsTicks >= 40) {
                    displayGuiScreen(new GuiInventory(thePlayer));
                    ionclient$next();
                }
                break;
            case 3:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("inventory");
                    IonVisuals.setMenuBlur(true);
                    ionclient$next();
                }
                break;
            case 4:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("inventory-blur");
                    displayGuiScreen(new GuiIngameMenu());
                    ionclient$next();
                }
                break;
            case 5:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("pause-blur");
                    displayGuiScreen(new GuiChat());
                    ionclient$next();
                }
                break;
            case 6:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("chat-sharp");
                    displayGuiScreen(null);
                    ionclient$look(90.0F, -10.0F);
                    IonVisuals.setTime(IonVisuals.TIME_SUNSET);
                    ionclient$next();
                }
                break;
            case 7:
                if (ionclient$visualsTicks >= 20) {
                    ionclient$shoot("sunset");
                    IonClient.LOGGER.info("[autotest] sunset: sun angle {}, the world's clock {}",
                            theWorld.getCelestialAngle(1.0F), theWorld.getWorldTime());
                    IonVisuals.setTime(IonVisuals.TIME_NIGHT);
                    ionclient$next();
                }
                break;
            case 8:
                if (ionclient$visualsTicks >= 20) {
                    ionclient$shoot("night");
                    IonVisuals.setTime(IonVisuals.TIME_SERVER);
                    thePlayer.sendChatMessage("/weather rain");
                    ionclient$next();
                }
                break;
            case 9:
                if (ionclient$visualsTicks >= 160) {
                    ionclient$shoot("rain");
                    IonVisuals.setClearWeather(true);
                    ionclient$next();
                }
                break;
            case 10:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("rain-cleared");
                    IonClient.LOGGER.info("[autotest] clear weather: rain drawn at {}, isRaining still {}",
                            theWorld.getRainStrength(1.0F), theWorld.isRaining());
                    IonVisuals.setClearWeather(false);
                    thePlayer.sendChatMessage("/weather clear");
                    ionclient$look(0.0F, 10.0F);
                    gameSettings.thirdPersonView = 1;
                    ionclient$next();
                }
                break;
            case 11:
                if (ionclient$visualsTicks >= 120) {
                    ionclient$shoot("third-person");
                    IonVisuals.setOwnNameTag(true);
                    ionclient$next();
                }
                break;
            case 12:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("third-person-name-tag");
                    displayGuiScreen(new GuiInventory(thePlayer));
                    ionclient$next();
                }
                break;
            case 13:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("third-person-inventory");
                    displayGuiScreen(null);
                    gameSettings.thirdPersonView = 0;
                    IonVisuals.setOwnNameTag(false);
                    ionclient$visualsHold = 1;
                    ionclient$next();
                }
                break;
            case 14:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("fire");
                    IonVisuals.setLowFire(true);
                    ionclient$next();
                }
                break;
            case 15:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("fire-low");
                    IonVisuals.setLowFire(false);
                    ionclient$visualsHold = 2;
                    ionclient$next();
                }
                break;
            case 16:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("hurt");
                    IonVisuals.setDamageTilt(false);
                    ionclient$next();
                }
                break;
            case 17:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("hurt-no-tilt");
                    IonVisuals.setDamageTilt(true);
                    ionclient$visualsHold = 0;
                    thePlayer.sendChatMessage("/effect @p minecraft:speed 60 4");
                    ionclient$next();
                }
                break;
            case 18:
                if (ionclient$visualsTicks >= 40) {
                    ionclient$shoot("speed");
                    IonVisuals.setDynamicFov(false);
                    ionclient$next();
                }
                break;
            case 19:
                if (ionclient$visualsTicks >= 40) {
                    ionclient$shoot("speed-steady-fov");
                    IonVisuals.setDynamicFov(true);
                    thePlayer.sendChatMessage("/effect @p clear");
                    ionclient$next();
                }
                break;
            case 20:
                if (ionclient$visualsTicks >= 40) {
                    ionclient$shoot("standing");
                    ionclient$visualsHold = 3;
                    ionclient$next();
                }
                break;
            case 21:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("bobbing");
                    IonVisuals.setMinimalBobbing(true);
                    ionclient$next();
                }
                break;
            case 22:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("bobbing-minimal");
                    IonVisuals.setMinimalBobbing(false);
                    ionclient$visualsHold = 0;
                    displayGuiScreen(new IonSettingsScreen(null));
                    ionclient$next();
                }
                break;
            case 23:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("settings-main");
                    displayGuiScreen(new IonSettingsScreen(null, IonSettingsMenu.PAGE_VISUALS));
                    ionclient$next();
                }
                break;
            case 24:
                if (ionclient$visualsTicks >= 10) {
                    ionclient$shoot("settings");
                    displayGuiScreen(null);
                    IonVisuals.setMenuBlur(false);
                    try {
                        IonSettings.save();
                    } catch (IOException e) {
                        IonClient.LOGGER.warn("Could not save the ION Client settings", e);
                    }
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
    private void ionclient$look(float yaw, float pitch) {
        thePlayer.rotationYaw = yaw;
        thePlayer.prevRotationYaw = yaw;
        thePlayer.rotationPitch = pitch;
        thePlayer.prevRotationPitch = pitch;
    }

    @Unique
    private void ionclient$next() {
        ionclient$visualsStep++;
        ionclient$visualsTicks = 0;
    }

    @Unique
    private void ionclient$shoot(String name) {
        IonClient.LOGGER.info("[autotest] saving ionclient-visuals-{}.png", name);
        ScreenShotHelper.saveScreenshot(mcDataDir, "ionclient-visuals-" + name + ".png", displayWidth, displayHeight, getFramebuffer());
    }
}
