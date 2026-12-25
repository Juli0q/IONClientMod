package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import org.lwjgl.input.Mouse;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;

/**
 * {@code IONCLIENT_AUTOTEST=modernblocks}: joins {@code -Dionclient.autotest.server=host:port}, which
 * runs IONPlugins' {@code ModernBlocksTestServer}, and goes through what modern blocks do: the same
 * place with the setting on and off, the lever and the item list, a block taken from there, placed and
 * broken, and the server moving the lever. Saves {@code ionclient-modernblocks-*.png} and logs PASS or FAIL.
 */
public final class ModernBlocksAutoTest {

    private static final BlockPos TARGET = new BlockPos(0, 64, 2);
    private static final BlockPos STAIRS = new BlockPos(2, 64, 2);
    /** Nothing is built here. */
    private static final BlockPos EMPTY = new BlockPos(-3, 64, 2);
    /** The lower half of the cherry door in the test world. */
    private static final BlockPos DOOR = new BlockPos(9, 64, 5);

    /** Where to stand for each picture: x, y, z, yaw, pitch. */
    private static final Object[][] SHOTS = {
        {"left", -5.5, 65.5, 1.5, 0, 12},
        {"signs", -5.5, 64.5, 2.2, 0, 5},
        {"right", 3, 65.5, 1, 0, 12},
        {"far-right", 9, 64.8, 2, 0, 12},
        {"water", 3, 66, 5.8, 0, 50},
        {"stands", 0.5, 64, 0.2, 180, 12},
        {"stands-back", 0.5, 64, -7, 0, 12},
        {"all", 0, 82, -12, 180, 40},
        {"kinds-near", -20, 74, -14, 180, 50},
        {"kinds-middle", 20, 74, -26, 180, 50},
        {"kinds-far", -20, 74, -40, 180, 50},
        {"kinds-end", 20, 74, -40, 180, 50},
    };

    private final Minecraft mc;
    private int shot;
    private int step;
    private int ticks;
    private boolean failed;
    private int flashes;

    public ModernBlocksAutoTest(Minecraft mc) {
        this.mc = mc;
    }

    /** One client tick; true once the game should quit. */
    public boolean tick() {
        ticks++;
        if (ticks > 500) {
            log("step " + step + " got stuck: FAIL");
            log("on " + mc.currentScreen + " " + disconnectReason());
            return true;
        }
        switch (step) {
            case 0:
                if (mc.currentScreen instanceof GuiMainMenu && ticks >= 40) {
                    check("ready on the title screen", ModernBlocks.ready());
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
                    check("the server announced modern blocks", BlockView.announced() && BlockView.shown() && BlockView.listsModern());
                    log(ModernOverlay.sectionCount() + " sections with modern blocks");
                    check("nothing is shown where nothing is", ModernOverlay.at(mc.theWorld, new BlockPos(0, 64, 12)) == null
                            && shownIn(0, 9, 15, 15) == 0);
                    check("the overlay arrived", ModernOverlay.sectionCount() > 10);
                    next();
                }
                break;
            case 2:
                shootAll("");
                break;
            case 3:
                setting(false);
                check("the setting hides all of it", !BlockView.offersItems() && ModernItems.of(CreativeTabs.tabBlock).isEmpty()
                        && ModernOverlay.isEmpty());
                next();
                break;
            case 4:
                shootAll("-legacy");
                break;
            case 5:
                setting(true);
                mc.gameSettings.hideGUI = false;
                look(0.5, 64, 0.5, 0, 45);
                openCreative(CreativeTabs.tabBlock);
                next();
                break;
            case 6:
                if (ticks >= 20) {
                    // The end of the list, where the modern blocks are.
                    scroll(0.55F);
                    next();
                }
                break;
            case 7:
                if (ticks == 5) {
                    shoot("creative-blocks");
                    openCreative(CreativeTabs.tabDecorations);
                    scroll(0.75F);
                } else if (ticks == 15) {
                    shoot("creative-decorations");
                    openCreative(CreativeTabs.tabRedstone);
                    scroll(0.6F);
                } else if (ticks == 25) {
                    shoot("creative-redstone");
                    hoverLever();
                } else if (ticks == 35) {
                    shoot("lever-modern");
                    CreativeLever.pull();
                } else if (ticks == 45) {
                    shoot("lever-legacy");
                    check("the lever lists 1.8 blocks only", ModernItems.of(CreativeTabs.tabBlock).isEmpty());
                    check("and the world stays modern", BlockView.shown() && !ModernOverlay.isEmpty());
                    CreativeLever.pull();
                    check("and modern ones again", !ModernItems.of(CreativeTabs.tabBlock).isEmpty());
                    mc.displayGuiScreen(new de.ionnetwork.client.gui.IonSettingsScreen(null));
                } else if (ticks == 50) {
                    shoot("settings");
                    openCreative(CreativeTabs.tabCombat);
                    scroll(1);
                } else if (ticks == 60) {
                    shoot("creative-combat");
                    openCreative(CreativeTabs.tabMaterials);
                    scroll(0.6F);
                } else if (ticks == 70) {
                    shoot("creative-materials");
                    openCreative(CreativeTabs.tabMisc);
                    scroll(0.7F);
                } else if (ticks == 80) {
                    shoot("creative-misc");
                    // Not just off the screen: the inventory has to be the open one again.
                    mc.thePlayer.closeScreen();
                    next();
                }
                break;
            case 8:
                if (ticks == 5) {
                    for (int slot = 1; slot <= 3; slot++) {
                        ItemStack stack = mc.thePlayer.inventory.mainInventory[slot];
                        log("slot " + slot + ": " + stack + " " + (stack == null ? "" : stack.getTagCompound()));
                    }
                    ItemStack planks = ModernItems.of(CreativeTabs.tabBlock).stream()
                            .filter(stack -> "cherry_planks".equals(ModernItems.nameOf(stack))).findFirst().get();
                    mc.thePlayer.inventory.currentItem = 0;
                    mc.thePlayer.inventory.mainInventory[0] = planks;
                    mc.playerController.sendSlotPacket(planks, 36);
                } else if (ticks == 25) {
                    ItemStack held = mc.thePlayer.inventory.mainInventory[0];
                    log("held: " + held + " " + (held == null ? "" : held.getTagCompound()));
                    check("the item came back as cherry planks", "cherry_planks".equals(ModernItems.nameOf(held)));
                    check("with the game's own name", held != null && "\u00a7rCherry Planks".equals(held.getDisplayName()));
                    place(held, TARGET);
                    // From the hotbar, where the server put them.
                    mc.thePlayer.inventory.currentItem = 1;
                    place(mc.thePlayer.inventory.mainInventory[1], STAIRS);
                    flashes = 0;
                    countFlashes();
                    check("placed blocks are modern before the server answers", flashes == 0);
                    ModernBlockState stairs = ModernOverlay.at(mc.theWorld, STAIRS);
                    log("stairs guessed as " + (stairs == null ? null : stairs.block.name) + ", player looks " + mc.thePlayer.rotationYaw);
                    check("the stairs stand the way the player looks", stairs != null && stairs.blockName().equals("cherry_stairs")
                            && stairs.block.name.is("facing", "south") && stairs.block.name.is("shape", "straight"));
                } else if (ticks > 25 && ticks < 45) {
                    countFlashes();
                } else if (ticks == 45) {
                    check("and never fall back to 1.8 ones", flashes == 0);
                    ModernBlockState shown = ModernOverlay.at(mc.theWorld, STAIRS);
                    check("the server has the stairs too", shown != null && shown.blockName().equals("cherry_stairs"));
                    shown = ModernOverlay.at(mc.theWorld, TARGET);
                    log("placed: world " + mc.theWorld.getBlockState(TARGET) + ", shown " + shown);
                    check("the placed block is shown as cherry planks", shown != null && shown.block.name.block.equals("cherry_planks"));
                    ItemStack picked = shown == null ? null : ModernItems.ofBlock(shown);
                    check("pick block gives cherry planks", "cherry_planks".equals(ModernItems.nameOf(picked)));
                    shoot("placed");
                    mc.effectRenderer.addBlockHitEffects(TARGET, EnumFacing.UP);
                    // Not left standing for the next run on this server.
                    mc.playerController.clickBlock(STAIRS, EnumFacing.UP);
                    mc.playerController.clickBlock(TARGET, EnumFacing.UP);
                    check("breaking it hides it at once", ModernOverlay.at(mc.theWorld, TARGET) == null);
                } else if (ticks == 48) {
                    shoot("broken");
                    check("every 1.8 block can stand beside a modern one", neighbourTrouble() == null);
                    look(9.5, 64, 2.5, 0, 0);
                    swingDoor(DOOR);
                    check("one half of the door lost its name", ModernOverlay.at(mc.theWorld, DOOR) == null
                            && ModernOverlay.at(mc.theWorld, DOOR.up()) != null);
                } else if (ticks == 65) {
                    check("and it stays broken", mc.theWorld.isAirBlock(TARGET) && ModernOverlay.at(mc.theWorld, TARGET) == null);
                    shoot("door-lower");
                    swingDoor(DOOR);
                    check("and has it again once the door is shut", ModernOverlay.at(mc.theWorld, DOOR) != null);
                    swingDoor(DOOR.up());
                    mc.thePlayer.sendChatMessage("legacy");
                    mc.thePlayer.inventory.currentItem = 4;
                    use("raw_iron");
                    check("raw iron is not placed as iron ore", mc.theWorld.isAirBlock(EMPTY));
                    use("shield");
                    check("nor a shield as a banner", mc.theWorld.isAirBlock(EMPTY));
                    use("axolotl_bucket");
                    look(-2.5, 64, 0.5, 0, 45);
                    mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, mc.thePlayer.getHeldItem());
                    check("nor a bucket of axolotl poured out", water(EMPTY) == 0);
                    // The armor slots of the inventory, from the head down.
                    String[] armor = {"turtle_helmet", "netherite_chestplate", "copper_leggings", "netherite_boots"};
                    for (int i = 0; i < armor.length; i++) {
                        mc.playerController.sendSlotPacket(item(armor[i]), 5 + i);
                    }
                    mc.playerController.sendSlotPacket(item("trident"), 40);
                } else if (ticks == 82) {
                    check("the player wears modern armor", "turtle_helmet".equals(ModernItems.nameOf(mc.thePlayer.getCurrentArmor(3)))
                            && "netherite_boots".equals(ModernItems.nameOf(mc.thePlayer.getCurrentArmor(0))));
                    int dressed = 0;
                    boolean framed = false;
                    for (net.minecraft.entity.Entity entity : mc.theWorld.loadedEntityList) {
                        if (entity instanceof net.minecraft.entity.item.EntityArmorStand) {
                            dressed += ModernItems.nameOf(((net.minecraft.entity.item.EntityArmorStand) entity).getCurrentArmor(3)) == null ? 0 : 1;
                        }
                        framed |= entity instanceof net.minecraft.entity.item.EntityItemFrame
                                && "mace".equals(ModernItems.nameOf(((net.minecraft.entity.item.EntityItemFrame) entity).getDisplayedItem()));
                    }
                    check("three armor stands wear modern helmets", dressed == 3);
                    check("and a frame holds a mace", framed);
                    look(0.5, 64, 0.5, 180, 10);
                    mc.gameSettings.thirdPersonView = 2;
                } else if (ticks == 84) {
                    shoot("worn");
                    mc.gameSettings.thirdPersonView = 0;
                } else if (ticks == 85) {
                    check("the server switches the list to 1.8 blocks", !BlockView.listsModern() && BlockView.shown());
                    shoot("door-upper");
                    swingDoor(DOOR.up());
                    BlockView.choose(true);
                    check("the player can overrule it", BlockView.listsModern());
                    BlockView.choose(false);
                    mc.thePlayer.sendChatMessage("modern");
                } else if (ticks == 105) {
                    check("the server switches the list to modern blocks", BlockView.listsModern());
                    BlockView.choose(true);
                    log(failed ? "FAILED" : "PASSED");
                    return true;
                }
                break;
            default:
                return true;
        }
        return false;
    }

    /** Goes through {@link #SHOTS}, giving the chunks time to be drawn at each. */
    private void shootAll(String suffix) {
        Object[] at = SHOTS[shot];
        if (ticks == 1) {
            look(number(at[1]), number(at[2]), number(at[3]), (float) number(at[4]), (float) number(at[5]));
        } else if (ticks >= (shot == 0 ? 50 : 18)) {
            shoot(at[0] + suffix);
            ticks = 0;
            if (++shot == SHOTS.length) {
                shot = 0;
                next();
            }
        }
    }

    private static ItemStack item(String name) {
        return ModernItems.of(CreativeTabs.tabAllSearch).stream().filter(stack -> name.equals(ModernItems.nameOf(stack))).findFirst().get();
    }

    /** Right-clicks the ground with an item the player holds from now on. */
    private void use(String name) {
        ItemStack stack = item(name);
        mc.thePlayer.inventory.mainInventory[mc.thePlayer.inventory.currentItem] = stack;
        place(stack, EMPTY);
    }

    private int water(BlockPos around) {
        int count = 0;
        for (BlockPos pos : BlockPos.getAllInBox(around.add(-2, -1, -2), around.add(2, 2, 2))) {
            count += mc.theWorld.getBlockState(pos).getBlock().getMaterial() == net.minecraft.block.material.Material.water ? 1 : 0;
        }
        return count;
    }

    private void place(ItemStack stack, BlockPos at) {
        mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, stack, at.down(), EnumFacing.UP,
                new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5));
    }

    /** Changes one half of a door as a server does that has not sent the new name yet. */
    private void swingDoor(BlockPos half) {
        IBlockState state = mc.theWorld.getBlockState(half);
        mc.theWorld.invalidateRegionAndSetBlock(half, state.getValue(BlockDoor.HALF) == BlockDoor.EnumDoorHalf.LOWER
                ? state.cycleProperty(BlockDoor.OPEN) : state.cycleProperty(BlockDoor.HINGE));
    }

    /**
     * Asks every state of every 1.8 block what the renderers ask, with nothing but modern blocks
     * around it that the same block stands in for. Returns the first one that cannot take it.
     */
    private String neighbourTrouble() {
        ModernBlock modern = ModernOverlay.at(mc.theWorld, DOOR).block;
        BlockPos middle = new BlockPos(0, 64, 0);
        String first = null;
        for (Block block : Block.blockRegistry) {
            for (IBlockState state : block.getBlockState().getValidStates()) {
                IBlockAccess world = surroundedBy(new ModernBlockState(modern, state), middle, state);
                try {
                    block.setBlockBoundsBasedOnState(world, middle);
                    block.colorMultiplier(world, middle, 0);
                    block.getActualState(state, world, middle);
                    for (EnumFacing side : EnumFacing.values()) {
                        block.shouldSideBeRendered(world, middle.offset(side), side);
                    }
                } catch (RuntimeException e) {
                    log(state + " beside a modern block: " + e);
                    first = first == null ? state.toString() : first;
                    break;
                }
            }
        }
        return first;
    }

    private static IBlockAccess surroundedBy(IBlockState around, BlockPos middle, IBlockState state) {
        return (IBlockAccess) Proxy.newProxyInstance(IBlockAccess.class.getClassLoader(), new Class<?>[]{IBlockAccess.class},
                (proxy, method, args) -> {
                    Class<?> type = method.getReturnType();
                    return type == IBlockState.class ? middle.equals(args[0]) ? state : around
                            : type == int.class ? (Object) 0
                            : type == boolean.class ? (Object) false
                            : type == BiomeGenBase.class ? BiomeGenBase.plains
                            : type == WorldType.class ? WorldType.DEFAULT : null;
                });
    }

    /** Counts the placed blocks that look like their stand-ins at the moment. */
    private void countFlashes() {
        for (BlockPos pos : new BlockPos[]{TARGET, STAIRS}) {
            if (ModernOverlay.at(mc.theWorld, pos) == null) {
                flashes++;
            }
        }
    }

    private static double number(Object value) {
        return ((Number) value).doubleValue();
    }

    /** How many modern blocks stand on the floor between two corners. */
    private int shownIn(int fromX, int fromZ, int toX, int toZ) {
        int count = 0;
        for (int x = fromX; x <= toX; x++) {
            for (int z = fromZ; z <= toZ; z++) {
                count += ModernOverlay.at(mc.theWorld, new BlockPos(x, 64, z)) == null ? 0 : 1;
            }
        }
        return count;
    }

    private void look(double x, double y, double z, float yaw, float pitch) {
        mc.thePlayer.capabilities.isFlying = true;
        mc.thePlayer.setVelocity(0, 0, 0);
        mc.thePlayer.setPositionAndRotation(x, y, z, yaw, pitch);
    }

    private void openCreative(CreativeTabs tab) {
        GuiContainerCreative screen = new GuiContainerCreative(mc.thePlayer);
        mc.displayGuiScreen(screen);
        ((CreativeLever.Screen) screen).ionclient$show(tab, 0);
    }

    private void scroll(float to) {
        ((CreativeLever.Screen) mc.currentScreen).ionclient$show(null, to);
    }

    private void hoverLever() {
        net.minecraft.client.gui.ScaledResolution scaled = new net.minecraft.client.gui.ScaledResolution(mc);
        int x = (scaled.getScaledWidth() + 195) / 2 + 12;
        int y = scaled.getScaledHeight() / 2;
        Mouse.setCursorPosition(x * scaled.getScaleFactor(), y * scaled.getScaleFactor());
    }

    private String disconnectReason() {
        if (mc.currentScreen instanceof GuiDisconnected) {
            for (Field field : GuiDisconnected.class.getDeclaredFields()) {
                if (field.getType() == IChatComponent.class) {
                    try {
                        field.setAccessible(true);
                        return ((IChatComponent) field.get(mc.currentScreen)).getUnformattedText();
                    } catch (IllegalAccessException e) {
                        return e.toString();
                    }
                }
            }
        }
        return "";
    }

    private static void setting(boolean modernBlocks) {
        IonSettings.setModernBlocks(modernBlocks);
        BlockView.changed();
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
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, "ionclient-modernblocks-" + name + ".png",
                mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private static void log(String message) {
        IonClient.LOGGER.info("[autotest] modern blocks: {}", message);
    }
}
