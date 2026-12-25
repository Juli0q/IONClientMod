package de.ionnetwork.client.mixin;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.game.IonVisuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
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

/**
 * Development self-test for Item Physics, inert unless {@code IONCLIENT_AUTOTEST=items} is in the
 * environment. It opens a flat world, drops single items, stacks and a heap on one spot, and saves
 * {@code screenshots/ionclient-items-*.png}: in the air, at rest, and the same without Item Physics.
 */
@Mixin(Minecraft.class)
public abstract class DevItemsTestMixin {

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
    private static final boolean ionclient$ITEMS_TEST = "items".equals(System.getenv("IONCLIENT_AUTOTEST"));

    @Unique
    private static final String[] ionclient$ITEMS = {
            "summon Item ~2.8 ~2.5 ~3 {Item:{id:\"minecraft:diamond_sword\",Count:1b},PickupDelay:32767}",
            "summon Item ~2.0 ~2.5 ~3 {Item:{id:\"minecraft:iron_ingot\",Count:64b},PickupDelay:32767}",
            "summon Item ~1.2 ~2.5 ~3 {Item:{id:\"minecraft:stone\",Count:1b},PickupDelay:32767}",
            "summon Item ~0.4 ~2.5 ~3 {Item:{id:\"minecraft:grass\",Count:20b},PickupDelay:32767}",
            "summon Item ~-0.4 ~2.5 ~3 {Item:{id:\"minecraft:cobblestone\",Count:64b},PickupDelay:32767}",
            "summon Item ~-1.2 ~2.5 ~3 {Item:{id:\"minecraft:stone_slab\",Count:33b},PickupDelay:32767}",
            "summon Item ~-2.0 ~2.5 ~3 {Item:{id:\"minecraft:chest\",Count:1b},PickupDelay:32767}",
            "summon Item ~-2.8 ~2.5 ~3 {Item:{id:\"minecraft:torch\",Count:16b},PickupDelay:32767}",
            "summon Item ~2.4 ~2.5 ~4.5 {Item:{id:\"minecraft:skull\",Count:1b},PickupDelay:32767}",
            "summon Item ~1.6 ~2.5 ~4.5 {Item:{id:\"minecraft:skull\",Count:5b,Damage:4s},PickupDelay:32767}",
            "summon Item ~0.8 ~2.5 ~4.5 {Item:{id:\"minecraft:banner\",Count:1b},PickupDelay:32767}",
            "summon Item ~0.0 ~2.5 ~4.5 {Item:{id:\"minecraft:ender_chest\",Count:20b},PickupDelay:32767}",
            "summon Item ~-0.8 ~2.5 ~4.5 {Item:{id:\"minecraft:stone_stairs\",Count:1b},PickupDelay:32767}",
            "summon Item ~-1.6 ~2.5 ~4.5 {Item:{id:\"minecraft:compass\",Count:1b},PickupDelay:32767}",
            "summon Item ~-2.4 ~2.5 ~4.5 {Item:{id:\"minecraft:potion\",Count:1b,Damage:8193s},PickupDelay:32767}",
            "summon Item ~ ~1.5 ~2 {Item:{id:\"minecraft:iron_helmet\",Count:1b},PickupDelay:32767}",
            "summon Item ~ ~1.5 ~2 {Item:{id:\"minecraft:iron_chestplate\",Count:1b},PickupDelay:32767}",
            "summon Item ~ ~1.5 ~2 {Item:{id:\"minecraft:bow\",Count:1b},PickupDelay:32767}",
            "summon Item ~ ~1.5 ~2 {Item:{id:\"minecraft:golden_apple\",Count:1b},PickupDelay:32767}",
            "summon Item ~ ~1.5 ~2 {Item:{id:\"minecraft:diamond\",Count:1b},PickupDelay:32767}"};

    @Unique
    private int ionclient$itemsStep;

    @Unique
    private int ionclient$itemsTicks;

    @Inject(method = "runTick", at = @At("TAIL"))
    private void ionclient$itemsTest(CallbackInfo ci) {
        if (!ionclient$ITEMS_TEST) {
            return;
        }
        ionclient$itemsTicks++;
        // Unattended: a window that loses focus must not pause the game under the test's feet.
        gameSettings.pauseOnLostFocus = false;
        switch (ionclient$itemsStep) {
            case 0:
                if (currentScreen instanceof GuiMainMenu && ionclient$itemsTicks >= 80) {
                    launchIntegratedServer("ionclient-itemstest", "ionclient-itemstest",
                            new WorldSettings(0L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT).enableCommands());
                    ionclient$next();
                }
                break;
            case 1:
                if (thePlayer != null && currentScreen == null && ionclient$itemsTicks >= 60) {
                    gameSettings.thirdPersonView = 0;
                    ionclient$look(0.0F, 40.0F);
                    IonVisuals.setItemPhysics(true);
                    for (String command : new String[]{"time set 6000", "weather clear", "kill @e[type=!Player]"}) {
                        thePlayer.sendChatMessage("/" + command);
                    }
                    ionclient$next();
                }
                break;
            case 2:
                if (ionclient$itemsTicks >= 40) {
                    for (String command : ionclient$ITEMS) {
                        thePlayer.sendChatMessage("/" + command);
                    }
                    ionclient$next();
                }
                break;
            case 3:
                if (ionclient$itemsTicks >= 8) {
                    ionclient$shoot("falling");
                    ionclient$next();
                }
                break;
            case 4:
                if (ionclient$itemsTicks >= 100) {
                    ionclient$shoot("resting");
                    IonVisuals.setItemPhysics(false);
                    ionclient$next();
                }
                break;
            case 5:
                if (ionclient$itemsTicks >= 10) {
                    ionclient$shoot("off");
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
        ionclient$itemsStep++;
        ionclient$itemsTicks = 0;
    }

    @Unique
    private void ionclient$shoot(String name) {
        IonClient.LOGGER.info("[autotest] saving ionclient-items-{}.png", name);
        ScreenShotHelper.saveScreenshot(mcDataDir, "ionclient-items-" + name + ".png", displayWidth, displayHeight, getFramebuffer());
    }
}
