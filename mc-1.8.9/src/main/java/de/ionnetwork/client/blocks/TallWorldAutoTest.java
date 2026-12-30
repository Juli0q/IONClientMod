package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonClient;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumSkyBlock;

/**
 * {@code IONCLIENT_AUTOTEST=tallworld}: joins {@code -Dionclient.autotest.server=host:port}, which runs
 * IONPlugins' {@code ModernBlocksTestServer}, and goes down its shaft to y -64: stands on the floor,
 * breaks and places a block, sees what the server changes, then the same from the platform at y 300.
 * Saves {@code ionclient-tallworld-*.png} and logs PASS or FAIL. The pictures need Ionium; without it
 * {@code -Dionclient.tallWorlds=force} checks the rest.
 */
public final class TallWorldAutoTest {

    private static final int X = 48;
    private static final BlockPos BREAK = new BlockPos(X + 5, -63, 5);
    private static final BlockPos PLACE = new BlockPos(X + 7, -63, 5);
    private static final BlockPos OTHERS = new BlockPos(X + 9, -62, 9);

    private final Minecraft mc;
    private int step;
    private int ticks;
    private boolean failed;

    public TallWorldAutoTest(Minecraft mc) {
        this.mc = mc;
    }

    /** One client tick; true once the game should quit. */
    public boolean tick() {
        ticks++;
        if (ticks > 500) {
            log("step " + step + " got stuck on " + mc.currentScreen + ": FAILED");
            return true;
        }
        switch (step) {
            case 0:
                if (mc.currentScreen instanceof GuiMainMenu && ticks >= 40) {
                    check("the hooks are in place", TallWorld.supported() && ModernBlocks.ready());
                    String[] server = System.getProperty("ionclient.autotest.server", "127.0.0.1:25599").split(":");
                    mc.displayGuiScreen(new GuiConnecting(mc.currentScreen, mc, server[0], Integer.parseInt(server[1])));
                    next();
                }
                break;
            case 1:
                if (mc.thePlayer != null && ticks >= 160) {
                    mc.displayGuiScreen(null);
                    mc.gameSettings.hideGUI = true;
                    mc.gameSettings.pauseOnLostFocus = false;
                    check("the server's world reaches from -64 to 319", TallWorld.minSection() == -4 && TallWorld.maxSection() == 20);
                    fly(X + 8.5, 20, 8.5, 0, 90);
                    next();
                }
                break;
            case 2:
                if (ticks == 40) {
                    shoot("shaft");
                    check("the floor is there", block(X + 1, -64, 2) == Blocks.stonebrick);
                    check("and its modern blocks", named(new BlockPos(X + 1, -64, 1), "cherry_planks"));
                    check("the sky reaches down", mc.theWorld.getLightFor(EnumSkyBlock.SKY, new BlockPos(X + 8, -63, 8)) > 0);
                    log("light at the bottom: sky " + mc.theWorld.getLightFor(EnumSkyBlock.SKY, new BlockPos(X + 8, -63, 8)) + ", beside the lantern "
                            + mc.theWorld.getLightFor(EnumSkyBlock.BLOCK, new BlockPos(X + 6, -62, 12)));
                    check("the lantern shines", mc.theWorld.getLightFor(EnumSkyBlock.BLOCK, new BlockPos(X + 6, -62, 12)) > 8);
                    fly(X + 6.5, -58, 3.5, 0, 35);
                    // Down to the floor, by the game's own physics.
                    mc.thePlayer.capabilities.isFlying = false;
                    next();
                }
                break;
            case 3:
                if (ticks == 40) {
                    log("standing at y " + mc.thePlayer.posY);
                    check("the player lands on the floor", Math.abs(mc.thePlayer.posY + 63) < 0.01 && mc.thePlayer.onGround);
                    shoot("floor");
                    check("the block to break is there", named(BREAK, "cherry_planks"));
                    mc.playerController.clickBlock(BREAK, EnumFacing.UP);
                    check("it is gone at once", mc.theWorld.isAirBlock(BREAK) && ModernOverlay.at(mc.theWorld, BREAK) == null);
                    // The server put cherry stairs into the second slot.
                    mc.thePlayer.inventory.currentItem = 1;
                    mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, mc.thePlayer.inventory.mainInventory[1], PLACE.down(),
                            EnumFacing.UP, new Vec3(PLACE.getX() + 0.5, PLACE.getY(), PLACE.getZ() + 0.5));
                    check("a block is placed at once", !mc.theWorld.isAirBlock(PLACE));
                    check("and is the modern one from the start", named(PLACE, "cherry_stairs"));
                    mc.thePlayer.sendChatMessage("tall");
                } else if (ticks == 80) {
                    check("the server heard of the broken block", block(BREAK.up(3)) == Blocks.gold_block);
                    check("and of the placed one", block(PLACE.up(3)) == Blocks.diamond_block);
                    check("the broken one stays gone", mc.theWorld.isAirBlock(BREAK));
                    check("the placed one is modern", named(PLACE, "cherry_stairs"));
                    check("what others build shows", named(OTHERS, "cherry_planks"));
                    check("above y 255 too", named(new BlockPos(X + 9, 301, 9), "cherry_planks"));
                    shoot("edited");
                    fly(X + 12.5, -30, 3.5, 40, 25);
                    next();
                }
                break;
            case 4:
                if (ticks == 30) {
                    shoot("walls");
                    fly(X + 8.5, 2.5, 3.5, 20, 10);
                } else if (ticks == 60) {
                    shoot("seam");
                    fly(X + 4.5, 304, 4.5, 0, 30);
                    mc.thePlayer.capabilities.isFlying = false;
                } else if (ticks == 100) {
                    log("standing at y " + mc.thePlayer.posY);
                    check("the player lands on the platform at y 300", Math.abs(mc.thePlayer.posY - 301) < 0.01);
                    shoot("platform");
                    log(failed ? "FAILED" : "PASSED");
                    return true;
                }
                break;
            default:
                return true;
        }
        return false;
    }

    private Block block(BlockPos pos) {
        return mc.theWorld.getBlockState(pos).getBlock();
    }

    private Block block(int x, int y, int z) {
        return block(new BlockPos(x, y, z));
    }

    private boolean named(BlockPos pos, String block) {
        ModernBlockState shown = ModernOverlay.at(mc.theWorld, pos);
        return shown != null && shown.blockName().equals(block);
    }

    private void fly(double x, double y, double z, float yaw, float pitch) {
        mc.thePlayer.capabilities.isFlying = true;
        mc.thePlayer.setVelocity(0, 0, 0);
        mc.thePlayer.setPositionAndRotation(x, y, z, yaw, pitch);
    }

    private void next() {
        step++;
        ticks = 0;
    }

    private void check(String what, boolean ok) {
        failed |= !ok;
        log(what + ": " + (ok ? "PASS" : "FAIL"));
    }

    private void shoot(String name) {
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, "ionclient-tallworld-" + name + ".png",
                mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private static void log(String message) {
        IonClient.LOGGER.info("[autotest] tall world: {}", message);
    }
}
