package de.ionnetwork.client.blocks;

import de.ionnetwork.client.sound.LegacySoundNames;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Breaking, placing and hitting a modern block sounds like that block, not like its 1.8 stand-in.
 *
 * <p>Breaking and hitting are the client's own sounds and are swapped as they start. Placing is not:
 * a 1.8 server sends that sound to everyone near, the player who placed the block included, while a
 * modern client plays its own at once. So this plays the player's own at once too and drops the
 * server's. Those of other players arrive before the block does and are held until it is named.
 */
public final class ModernSounds {

    /** A server sends the sound of a placed block at volume 0.65 or more; steps and the like are quieter. */
    private static final float PLACING_VOLUME = 0.6F;
    private static final int ECHO_TICKS = 100;
    private static final int GONE_TICKS = 20;
    /** How long a sound waits for its block, and how long for the block's name after that. */
    private static final int HOLD_TICKS = 4;
    private static final int NAME_TICKS = 2;

    private static final class Gone {
        final ModernBlockState state;
        final int tick;

        Gone(ModernBlockState state, int tick) {
            this.state = state;
            this.tick = tick;
        }
    }

    private static final class Held {
        final double x;
        final double y;
        final double z;
        final String name;
        final float volume;
        final float pitch;
        int ticks;
        int unnamed;

        Held(double x, double y, double z, String name, float volume, float pitch) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.name = name;
            this.volume = volume;
            this.pitch = pitch;
        }

        BlockPos pos() {
            return new BlockPos(x, y, z);
        }
    }

    private static int now;
    /** Where the player just placed a block and heard it, with the tick of it. */
    private static final Map<BlockPos, Integer> HEARD = new HashMap<BlockPos, Integer>();
    /** Modern blocks that were there a moment ago: some servers clear the block before they say it broke. */
    private static final Map<BlockPos, Gone> GONE = new HashMap<BlockPos, Gone>();
    private static final List<Held> HELD = new ArrayList<Held>();
    /** The 1.8 names that ViaVersion gives the placing sounds of modern blocks. */
    private static Set<String> placingNames;

    private ModernSounds() {
    }

    /** The player placed a block. */
    static void placed(BlockPos pos, String block) {
        ModernSoundFiles.Type type = ModernSoundFiles.of(block);
        if (type != null && playPlacing(type, pos)) {
            HEARD.put(pos, now);
        }
    }

    /**
     * The server plays a sound.
     *
     * @return whether it is taken care of and must not play now
     */
    public static boolean serverSound(WorldClient world, double x, double y, double z, String name, float volume, float pitch) {
        if (!BlockView.shown() || !BlockView.announced() && ModernOverlay.isEmpty() || volume < PLACING_VOLUME
                || !centred(x) || !centred(y) || !centred(z) || !name.startsWith("dig.") && !placingNames().contains(name)) {
            return false;
        }
        BlockPos pos = new BlockPos(x, y, z);
        if (HEARD.remove(pos) != null) {
            return true;
        }
        ModernBlockState shown = ModernOverlay.at(world, pos);
        if (shown != null) {
            return playInstead(shown, pos, name);
        }
        if (!world.getBlockState(pos).getBlock().getMaterial().isReplaceable()) {
            return false;
        }
        HELD.add(new Held(x, y, z, name, volume, pitch));
        return true;
    }

    /** A block is about to be replaced. */
    public static void replacing(WorldClient world, BlockPos pos, IBlockState state) {
        ModernBlockState shown = ModernOverlay.at(world, pos);
        if (shown != null && shown.standIn.getBlock() != state.getBlock()) {
            GONE.put(pos, new Gone(shown, now));
        }
    }

    /**
     * The sound of a breaking block.
     *
     * @param stateId the 1.8 block that broke, as the game's effect carries it
     * @return the modern block's sound, {@code sound} when it was none, or null for silence
     */
    public static ISound breaking(WorldClient world, BlockPos pos, int stateId, ISound sound) {
        ModernBlockState broken = ModernOverlay.at(world, pos);
        if (broken == null) {
            Gone gone = GONE.remove(pos);
            broken = gone == null ? null : gone.state;
        }
        if (broken == null || broken.standIn.getBlock() != Block.getBlockById(stateId & 4095)) {
            return sound;
        }
        ModernSoundFiles.Type type = ModernSoundFiles.of(broken.blockName());
        return type == null || !available(type.breaking) ? sound
                : record(type.breaking, (type.volume + 1) / 2, type.pitch * 0.8F, pos);
    }

    /** The sound of a block being hit, while the player breaks it; null for silence. */
    public static ISound hitting(WorldClient world, BlockPos pos, ISound sound) {
        ModernBlockState shown = ModernOverlay.at(world, pos);
        ModernSoundFiles.Type type = shown == null ? null : ModernSoundFiles.of(shown.blockName());
        return type == null || !available(type.hitting) ? sound
                : record(type.hitting, (type.volume + 1) / 8, type.pitch * 0.5F, pos);
    }

    public static void tick(WorldClient world) {
        now++;
        for (Iterator<Held> sounds = HELD.iterator(); sounds.hasNext(); ) {
            Held held = sounds.next();
            BlockPos pos = held.pos();
            ModernBlockState shown = ModernOverlay.at(world, pos);
            boolean there = !world.getBlockState(pos).getBlock().getMaterial().isReplaceable();
            if (shown == null && ++held.ticks < HOLD_TICKS && !(there && ++held.unnamed >= NAME_TICKS)) {
                continue;
            }
            sounds.remove();
            if (shown == null || !playInstead(shown, pos, held.name)) {
                world.playSound(held.x, held.y, held.z, held.name, held.volume, held.pitch, false);
            }
        }
        HEARD.values().removeIf(tick -> now - tick > ECHO_TICKS);
        GONE.values().removeIf(gone -> now - gone.tick > GONE_TICKS);
    }

    static void clear() {
        HEARD.clear();
        GONE.clear();
        HELD.clear();
    }

    /** Plays the placing sound of a modern block if {@code name} is what a 1.8 client is sent for it. */
    private static boolean playInstead(ModernBlockState shown, BlockPos pos, String name) {
        ModernSoundFiles.Type type = ModernSoundFiles.of(shown.blockName());
        return type != null && (name.startsWith("dig.") || name.equals(legacy(type.placing))) && playPlacing(type, pos);
    }

    private static boolean playPlacing(ModernSoundFiles.Type type, BlockPos pos) {
        if (!available(type.placing)) {
            return false;
        }
        ISound sound = record(type.placing, (type.volume + 1) / 2, type.pitch * 0.8F, pos);
        if (sound != null) {
            Minecraft.getMinecraft().getSoundHandler().playSound(sound);
        }
        return true;
    }

    private static ISound record(String event, float volume, float pitch, BlockPos pos) {
        return event.equals(ModernSoundFiles.SILENCE) ? null : new PositionedSoundRecord(ModernSoundFiles.location(event), volume, pitch,
                pos.getX() + 0.5F, pos.getY() + 0.5F, pos.getZ() + 0.5F);
    }

    /** Whether the sound can be played, from its own files or a resource pack's, or is silence. */
    private static boolean available(String event) {
        return event.equals(ModernSoundFiles.SILENCE) || Minecraft.getMinecraft().getSoundHandler().getSound(ModernSoundFiles.location(event)) != null;
    }

    private static boolean centred(double at) {
        return at - Math.floor(at) == 0.5;
    }

    private static Set<String> placingNames() {
        if (placingNames == null) {
            Set<String> names = new HashSet<String>();
            for (String event : ModernSoundFiles.events()) {
                if (event.endsWith(".place")) {
                    names.add(legacy(event));
                }
            }
            placingNames = names;
        }
        return placingNames;
    }

    private static String legacy(String event) {
        ResourceLocation legacy = LegacySoundNames.legacy(new ResourceLocation(event));
        return legacy == null ? null : legacy.getResourcePath();
    }
}
