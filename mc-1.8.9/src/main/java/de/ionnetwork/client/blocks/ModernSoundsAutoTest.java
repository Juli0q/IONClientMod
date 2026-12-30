package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonBlocksProtocol;
import de.ionnetwork.client.IonClient;
import de.ionnetwork.client.IonSettings;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S28PacketEffect;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import paulscode.sound.SoundBuffer;
import paulscode.sound.codecs.CodecJOrbis;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * {@code IONCLIENT_AUTOTEST=modernsounds}: checks in a world of its own which sounds start when modern
 * blocks are placed, hit and broken, by the player and by others, and that the game can read every sound
 * file. Needs no server, and logs PASS or FAIL.
 */
public final class ModernSoundsAutoTest {

    private static final String CHERRY_PLANKS = "minecraft:cherry_planks";
    private static final String WORLD = "ionclient-modernsoundstest";
    private static final String PLACE = "ionclient:block.cherry_wood.place";
    private static final String BREAK = "ionclient:block.cherry_wood.break";
    private static final String HIT = "ionclient:block.cherry_wood.hit";
    private static final String OLD = "minecraft:dig.wood";

    private static ModernSoundsAutoTest running;

    private final Minecraft mc;
    private final List<String> heard = Collections.synchronizedList(new ArrayList<String>());
    private IBlockState standIn;
    private BlockPos own;
    private BlockPos other;
    private int step;
    private int ticks;
    private boolean failed;

    public ModernSoundsAutoTest(Minecraft mc) {
        this.mc = mc;
        running = this;
    }

    /** A sound starts. */
    public static void played(ISound started) {
        if (running == null) {
            return;
        }
        String sound = started.getSoundLocation().toString();
        if (sound.contains("block.") || sound.contains("dig.") || sound.contains("step.")) {
            running.heard.add(sound);
        }
    }

    /** One client tick; true once the game should quit. */
    public boolean tick() {
        ticks++;
        mc.gameSettings.pauseOnLostFocus = false;
        if (ticks > 1200) {
            check("step " + step + " finished", false);
            return true;
        }
        switch (step) {
            case 0:
                if (mc.currentScreen instanceof GuiMainMenu && ticks >= 40) {
                    mc.launchIntegratedServer(WORLD, WORLD,
                            new WorldSettings(0L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
                    next();
                }
                break;
            case 1:
                if (mc.thePlayer != null && mc.currentScreen == null && ticks >= 60 && complete()) {
                    check("modern blocks are ready", ModernBlocks.ready());
                    BlockView.handle(IonBlocksProtocol.encodeCreative(IonBlocksProtocol.LIST_MODERN, 1000, "26.2"));
                    readAll();
                    BlockPos feet = new BlockPos(mc.thePlayer);
                    own = feet.add(2, 0, 0);
                    other = feet.add(-2, 0, 0);
                    for (int slot = 0; slot < 9; slot++) {
                        mc.thePlayer.inventory.mainInventory[slot] = null;
                    }
                    ItemStack planks = ModernItems.of(CreativeTabs.tabBlock).stream()
                            .filter(stack -> "cherry_planks".equals(ModernItems.nameOf(stack))).findFirst().get();
                    standIn = Block.getBlockFromItem(planks.getItem()).getStateFromMeta(planks.getMetadata());
                    mc.thePlayer.inventory.currentItem = 0;
                    mc.thePlayer.inventory.mainInventory[0] = planks;
                    mc.playerController.sendSlotPacket(planks, 36);
                    next();
                }
                break;
            case 2:
                if (ticks == 10) {
                    heard.clear();
                    mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, mc.thePlayer.getHeldItem(), own.down(),
                            EnumFacing.UP, new Vec3(own.getX() + 0.5, own.getY(), own.getZ() + 0.5));
                    expect("the player hears the placed block at once", PLACE);
                } else if (ticks == 30) {
                    expectNothing("and not the server's sound for it");
                    check("the block is still modern", ModernOverlay.at(mc.theWorld, own) != null);
                } else if (ticks == 40) {
                    heard.clear();
                    mc.playerController.clickBlock(own, EnumFacing.UP);
                    expect("breaking it", BREAK);
                } else if (ticks == 60) {
                    expectNothing("and nothing after that");
                    next();
                }
                break;
            case 3:
                if (ticks == 1) {
                    serverSound("dig.wood");
                    expectNothing("another player's block waits");
                } else if (ticks == 2) {
                    mc.theWorld.invalidateRegionAndSetBlock(other, standIn);
                } else if (ticks == 3) {
                    name(CHERRY_PLANKS);
                } else if (ticks == 12) {
                    expect("and sounds modern once it is named", PLACE);
                    mc.theWorld.invalidateRegionAndSetBlock(other, Blocks.air.getDefaultState());
                    name(null);
                    mc.getNetHandler().handleEffect(new S28PacketEffect(2001, other, Block.getStateId(standIn), false));
                    expect("another player breaks it, cleared before the effect", BREAK);
                } else if (ticks == 14) {
                    mc.theWorld.invalidateRegionAndSetBlock(other, standIn);
                    name(CHERRY_PLANKS);
                    mc.getNetHandler().handleEffect(new S28PacketEffect(2001, other, Block.getStateId(standIn), false));
                    expect("and with the effect first", BREAK);
                    mc.theWorld.invalidateRegionAndSetBlock(other, Blocks.air.getDefaultState());
                    name(null);
                } else if (ticks == 40) {
                    serverSound("dig.wood");
                    mc.theWorld.invalidateRegionAndSetBlock(other, standIn);
                } else if (ticks == 50) {
                    expect("a 1.8 block keeps its placing sound", OLD);
                    mc.getNetHandler().handleEffect(new S28PacketEffect(2001, other, Block.getStateId(standIn), false));
                    expect("and its breaking sound", OLD);
                    name(CHERRY_PLANKS);
                    hit();
                    expect("hitting a modern block", HIT);
                    name("minecraft:resin_block");
                    hit();
                    expectNothing("resin is silent when hit");
                    name(CHERRY_PLANKS);
                    IonSettings.setModernBlocks(false);
                    BlockView.changed();
                    mc.getNetHandler().handleEffect(new S28PacketEffect(2001, other, Block.getStateId(standIn), false));
                    expect("with modern blocks off it is the 1.8 sound", OLD);
                    IonSettings.setModernBlocks(true);
                    BlockView.changed();
                    log(failed ? "FAILED" : "PASSED");
                    return true;
                }
                break;
            default:
                return true;
        }
        return false;
    }

    private static boolean complete() {
        for (String event : ModernSoundFiles.events()) {
            if (ModernSoundFiles.sound(event) == null) {
                return false;
            }
        }
        return true;
    }

    /** Decodes each file the way the game's sound system does. */
    private void readAll() {
        int read = 0;
        List<String> broken = new ArrayList<String>();
        for (java.io.File file : ModernSoundFiles.files()) {
            CodecJOrbis codec = new CodecJOrbis();
            try {
                SoundBuffer buffer = codec.initialize(file.toURI().toURL()) ? codec.readAll() : null;
                if (buffer == null || buffer.audioData == null || buffer.audioData.length == 0) {
                    broken.add(file.getName());
                } else {
                    read++;
                }
            } catch (java.net.MalformedURLException e) {
                broken.add(file.getName());
            } finally {
                codec.cleanup();
            }
        }
        check(read + " sound files can be read, not " + broken, read > 0 && broken.isEmpty());
    }

    /** Starts to break the other player's block. The server has none there, and would break it at once: it has the player in creative. */
    private void hit() {
        mc.playerController.setGameType(WorldSettings.GameType.SURVIVAL);
        // The game waits five calls after a block broken in creative, starts with the next and sounds from then on.
        for (int i = 0; i < 8; i++) {
            mc.playerController.onPlayerDamageBlock(other, EnumFacing.UP);
        }
        mc.playerController.resetBlockRemoving();
        mc.playerController.setGameType(WorldSettings.GameType.CREATIVE);
    }

    private void serverSound(String name) {
        mc.getNetHandler().handleSoundEffect(new S29PacketSoundEffect(name,
                other.getX() + 0.5, other.getY() + 0.5, other.getZ() + 0.5, 1, 0.8F));
    }

    /** What the server says on the channel about the other player's block. */
    private void name(String state) {
        short position = (short) ((other.getY() & 15) << 8 | (other.getZ() & 15) << 4 | other.getX() & 15);
        ModernOverlay.update(mc.theWorld, other.getX() >> 4, other.getZ() >> 4,
                new IonBlocksProtocol.Section(other.getY() >> 4, new short[]{position}, new String[]{state}));
    }

    private void expect(String what, String... sounds) {
        check(what + ": " + heard, heard.equals(Arrays.asList(sounds)));
        heard.clear();
    }

    private void expectNothing(String what) {
        expect(what);
    }

    private void check(String what, boolean ok) {
        failed |= !ok;
        log(what + ": " + (ok ? "PASS" : "FAIL"));
    }

    private static void log(String text) {
        IonClient.LOGGER.info("[modernsounds] {}", text);
    }

    private void next() {
        step++;
        ticks = 0;
    }
}
