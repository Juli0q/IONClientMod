package de.ionnetwork.client.blocks;

import de.ionnetwork.client.IonClient;
import net.minecraft.client.audio.ISoundEventAccessor;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.audio.SoundEventAccessorComposite;
import net.minecraft.client.audio.SoundPoolEntry;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * What modern blocks sound like, and the sound files for it.
 *
 * <p>Unlike the textures the sounds are not in the client jar: Mojang serves each as a file of its own,
 * named by its hash. {@code sounds.txt} lists the ones needed. A file is taken from the launcher's own
 * assets if a modern version is installed there, and otherwise downloaded once into
 * {@code <gameDir>/ionclient/modern-sounds}. A sound whose files are not there yet does not play, and
 * the 1.8 block's is heard instead.
 */
public final class ModernSoundFiles {

    private static final String LIST = "/assets/ionclient/modern_blocks/sounds.txt";
    private static final String SERVER = "https://resources.download.minecraft.net/";
    private static final String DOMAIN = "ionclient";
    private static final String FOLDER = "sounds/modern/";
    private static final String ENDING = ".ogg";
    private static final int THREADS = 4;
    private static final int TIMEOUT_MILLIS = 15000;
    /** So many files in a row that cannot be had, and the rest waits for the next start. */
    private static final int GIVE_UP_AFTER = 8;

    /** What the modern game calls a sound that is meant not to be heard. */
    static final String SILENCE = "intentionally_empty";

    /** A block's sounds, by the modern game's names. */
    static final class Type {
        final float volume;
        final float pitch;
        final String breaking;
        final String placing;
        final String hitting;

        private Type(String[] fields) {
            volume = Float.parseFloat(fields[2]);
            pitch = Float.parseFloat(fields[3]);
            breaking = fields[4];
            placing = fields[5];
            hitting = fields[6];
        }
    }

    private static final class Choice {
        final String file;
        final double volume;
        final double pitch;

        private Choice(String text) {
            String[] fields = text.split("\\*");
            file = fields[0];
            volume = fields.length > 1 ? Double.parseDouble(fields[1]) : 1;
            pitch = fields.length > 1 ? Double.parseDouble(fields[2]) : 1;
        }
    }

    private static final class Asset {
        final String name;
        final String hash;
        final long size;

        private Asset(String[] fields) {
            name = fields[1];
            hash = fields[2];
            size = Long.parseLong(fields[3]);
        }

        String path() {
            return hash.substring(0, 2) + "/" + hash;
        }
    }

    private static final Map<String, Type> TYPES = new HashMap<String, Type>();
    private static final Map<String, List<Choice>> EVENTS = new HashMap<String, List<Choice>>();
    private static final List<Asset> ASSETS = new ArrayList<Asset>();
    /** The files that are on the disk, by the game's name for them. */
    private static final Map<String, File> FILES = new ConcurrentHashMap<String, File>();
    private static final Map<String, SoundEventAccessorComposite> SOUNDS = new ConcurrentHashMap<String, SoundEventAccessorComposite>();

    static {
        try (InputStream in = ModernSoundFiles.class.getResourceAsStream(LIST);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String[] fields = line.split(" ");
                if (fields[0].equals("type")) {
                    Type type = new Type(fields);
                    for (String block : fields[7].split(",")) {
                        TYPES.put(block, type);
                    }
                } else if (fields[0].equals("event")) {
                    List<Choice> choices = new ArrayList<Choice>();
                    for (int i = 2; i < fields.length; i++) {
                        choices.add(new Choice(fields[i]));
                    }
                    EVENTS.put(fields[1], choices);
                } else if (fields[0].equals("file")) {
                    ASSETS.add(new Asset(fields));
                }
            }
        } catch (IOException | RuntimeException e) {
            IonClient.LOGGER.warn("Cannot read the list of modern block sounds", e);
        }
    }

    private ModernSoundFiles() {
    }

    /** The sounds of a block ({@code cherry_planks}), or null when it is not known or silent. */
    static Type of(String block) {
        return TYPES.get(block);
    }

    static Collection<String> events() {
        return EVENTS.keySet();
    }

    static Collection<File> files() {
        return FILES.values();
    }

    /** The name under which the sound handler is asked for a modern sound. */
    static ResourceLocation location(String event) {
        return new ResourceLocation(DOMAIN, event);
    }

    /** The modern sound's name if {@code location} is one of {@link #location}, or null. */
    public static String event(ResourceLocation location) {
        return location != null && DOMAIN.equals(location.getResourceDomain()) && EVENTS.containsKey(location.getResourcePath())
                ? location.getResourcePath() : null;
    }

    /** What to play for a modern sound, or null while its files are not all there. */
    public static SoundEventAccessorComposite sound(String event) {
        SoundEventAccessorComposite sound = SOUNDS.get(event);
        if (sound != null || !EVENTS.containsKey(event)) {
            return sound;
        }
        sound = new SoundEventAccessorComposite(location(event), 1, 1, SoundCategory.BLOCKS);
        for (Choice choice : EVENTS.get(event)) {
            if (!FILES.containsKey(choice.file)) {
                return null;
            }
            sound.addSoundToEventPool(new Entry(choice));
        }
        SOUNDS.put(event, sound);
        return sound;
    }

    private static final class Entry implements ISoundEventAccessor<SoundPoolEntry> {
        private final Choice choice;

        private Entry(Choice choice) {
            this.choice = choice;
        }

        @Override
        public int getWeight() {
            return 1;
        }

        /** A new one each time, since the caller changes it. */
        @Override
        public SoundPoolEntry cloneEntry() {
            return new SoundPoolEntry(new ResourceLocation(DOMAIN, FOLDER + choice.file + ENDING), choice.pitch, choice.volume, false);
        }
    }

    /** The file behind a sound's resource, or null when it is none of these. */
    static File file(ResourceLocation location) {
        String path = location.getResourcePath();
        return DOMAIN.equals(location.getResourceDomain()) && path.startsWith(FOLDER) && path.endsWith(ENDING)
                ? FILES.get(path.substring(FOLDER.length(), path.length() - ENDING.length())) : null;
    }

    // Getting the files

    /** Looks for the files and downloads the missing ones, in the background. */
    static void start(File gameDir, File launcherAssets) {
        Thread finder = new Thread(() -> {
            File folder = new File(new File(gameDir, "ionclient"), "modern-sounds");
            Queue<Asset> missing = new ConcurrentLinkedQueue<Asset>();
            for (Asset asset : ASSETS) {
                File own = new File(folder, asset.path());
                File launchers = new File(new File(launcherAssets, "objects"), asset.path());
                if (own.length() == asset.size) {
                    FILES.put(asset.name, own);
                } else if (launchers.length() == asset.size) {
                    FILES.put(asset.name, launchers);
                } else {
                    missing.add(asset);
                }
            }
            if (!missing.isEmpty()) {
                download(folder, missing);
            }
        }, "ION modern sounds");
        run(finder);
    }

    private static void download(File folder, Queue<Asset> missing) {
        IonClient.LOGGER.info("Downloading {} sounds of modern blocks", missing.size());
        AtomicInteger failures = new AtomicInteger();
        AtomicInteger running = new AtomicInteger(THREADS);
        for (int i = 0; i < THREADS; i++) {
            run(new Thread(() -> {
                for (Asset asset = missing.poll(); asset != null && failures.get() < GIVE_UP_AFTER; asset = missing.poll()) {
                    try {
                        FILES.put(asset.name, download(folder, asset));
                        failures.set(0);
                    } catch (IOException | RuntimeException e) {
                        failures.incrementAndGet();
                        IonClient.LOGGER.warn("Cannot download the sound {}: {}", asset.name, e.toString());
                    }
                }
                if (running.decrementAndGet() == 0) {
                    IonClient.LOGGER.info("{} of {} sounds of modern blocks are there", FILES.size(), ASSETS.size());
                }
            }, "ION modern sounds " + (i + 1)));
        }
    }

    private static File download(File folder, Asset asset) throws IOException {
        File target = new File(folder, asset.path());
        Files.createDirectories(target.getParentFile().toPath());
        HttpURLConnection connection = (HttpURLConnection) new URL(SERVER + asset.path()).openConnection();
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestProperty("User-Agent", "IONClient/" + IonClient.VERSION);
        // Read to the end and closed, but not disconnected: the next file comes over the same connection.
        byte[] bytes = new byte[(int) asset.size];
        try (InputStream in = connection.getInputStream()) {
            int length = 0;
            for (int read = 0; read >= 0 && length < bytes.length; length += Math.max(read, 0)) {
                read = in.read(bytes, length, bytes.length - length);
            }
            if (length != bytes.length || in.read() >= 0 || !asset.hash.equals(sha1(bytes))) {
                throw new IOException("the file is not the expected one");
            }
        }
        File part = new File(folder, asset.hash + ".part");
        Files.write(part.toPath(), bytes);
        Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        return target;
    }

    private static String sha1(byte[] bytes) {
        try {
            StringBuilder hex = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-1").digest(bytes)) {
                hex.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void run(Thread thread) {
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    static InputStream open(File file) throws IOException {
        return new FileInputStream(file);
    }
}
