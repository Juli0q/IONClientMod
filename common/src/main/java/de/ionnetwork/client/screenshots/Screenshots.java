package de.ionnetwork.client.screenshots;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The game's screenshots folder as the viewer shows it: every PNG in it, newest first, with what
 * can be said about each one (when it was taken, its size in pixels and on disk).
 *
 * <p>Pure Java 8, no Minecraft imports; each version passes its {@code screenshots} folder in.
 */
public final class Screenshots {

    public static final String TITLE = "Screenshots";
    /** The key's name in Controls, and the pause menu button's label. */
    public static final String KEY_NAME = "Screenshots";

    /** Vanilla names a screenshot after the moment it was taken, with "_2" and up for the same second. */
    private static final String NAME_PATTERN = "yyyy-MM-dd_HH.mm.ss";

    private Screenshots() {
    }

    /** One screenshot file. */
    public static final class Shot {
        public final File file;
        public final String name;
        /** When it was taken, in epoch milliseconds: from its name when vanilla named it, else the file's date. */
        public final long taken;
        /** The file's date, which with its size tells a screenshot from another one that later got the same name. */
        public final long modified;
        /** Bytes on disk. */
        public final long size;
        /** Pixels, or 0 when the file's header could not be read. */
        public final int width;
        public final int height;

        public Shot(File file, long taken, long modified, long size, int width, int height) {
            this.file = file;
            this.name = file.getName();
            this.taken = taken;
            this.modified = modified;
            this.size = size;
            this.width = width;
            this.height = height;
        }

        /** "1920 × 1080", or nothing for a file whose header could not be read. */
        public String dimensions() {
            return width > 0 ? width + " × " + height : "";
        }
    }

    /** Every PNG in {@code dir}, newest first. A missing folder is an empty list. */
    public static List<Shot> list(File dir) {
        List<Shot> shots = new ArrayList<>();
        File[] files = dir == null ? null : dir.listFiles();
        if (files == null) {
            return shots;
        }
        for (File file : files) {
            if (!file.isFile() || !file.getName().toLowerCase(Locale.ROOT).endsWith(".png")) {
                continue;
            }
            int[] size = pngSize(file);
            long modified = file.lastModified();
            shots.add(new Shot(file, takenAt(file.getName(), modified), modified, file.length(), size[0], size[1]));
        }
        Collections.sort(shots, (a, b) -> a.taken != b.taken ? Long.compare(b.taken, a.taken) : b.name.compareTo(a.name));
        return shots;
    }

    /** The moment in a vanilla screenshot name ({@code 2026-12-25_14.03.11.png}), else {@code fallback}. */
    public static long takenAt(String name, long fallback) {
        if (name.length() < NAME_PATTERN.length()) {
            return fallback;
        }
        SimpleDateFormat format = new SimpleDateFormat(NAME_PATTERN, Locale.ROOT);
        format.setLenient(false);
        try {
            return format.parse(name.substring(0, NAME_PATTERN.length())).getTime();
        } catch (ParseException e) {
            return fallback;
        }
    }

    /** Width and height from a PNG's header, without decoding it; zeros when it is not a PNG. */
    public static int[] pngSize(File file) {
        try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
            // Signature, then the IHDR chunk: length, "IHDR", width, height.
            if (in.readLong() != 0x89504E470D0A1A0AL) {
                return new int[]{0, 0};
            }
            in.readInt();
            if (in.readInt() != 0x49484452) {
                return new int[]{0, 0};
            }
            int width = in.readInt();
            int height = in.readInt();
            return width > 0 && height > 0 ? new int[]{width, height} : new int[]{0, 0};
        } catch (IOException e) {
            return new int[]{0, 0};
        }
    }

    public static long totalSize(List<Shot> shots) {
        long total = 0;
        for (Shot shot : shots) {
            total += shot.size;
        }
        return total;
    }

    /** "812 KB", "1.4 MB", "2.31 GB". */
    public static String formatSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return Math.round(bytes / 1024.0) + " KB";
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024));
        }
        return String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024 * 1024));
    }

    /** The day a shot was taken on, as the list's headings say it: "Today", "Yesterday", "25 December 2026". */
    public static String dayLabel(long taken, long now) {
        if (sameDay(taken, now)) {
            return "Today";
        }
        Calendar yesterday = Calendar.getInstance();
        yesterday.setTimeInMillis(now);
        yesterday.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(taken, yesterday.getTimeInMillis())) {
            return "Yesterday";
        }
        return new SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH).format(new Date(taken));
    }

    /** "14:03". */
    public static String timeLabel(long taken) {
        return new SimpleDateFormat("HH:mm", Locale.ROOT).format(new Date(taken));
    }

    /** "25 December 2026, 14:03". */
    public static String dateLabel(long taken) {
        return new SimpleDateFormat("d MMMM yyyy, HH:mm", Locale.ENGLISH).format(new Date(taken));
    }

    /** The line under the list's title: how many there are and what they take up. */
    public static String summary(List<Shot> shots) {
        if (shots.isEmpty()) {
            return "";
        }
        return shots.size() + (shots.size() == 1 ? " screenshot" : " screenshots") + " · " + formatSize(totalSize(shots));
    }

    /** One shot in a line, for the list (the day is in its heading): name, time, pixels, size. */
    public static String listLine(Shot shot) {
        return join(shot.name, timeLabel(shot.taken), shot.dimensions(), formatSize(shot.size));
    }

    /** One shot in a line, for the full view (under its name): date, pixels, size. */
    public static String viewLine(Shot shot) {
        return join(dateLabel(shot.taken), shot.dimensions(), formatSize(shot.size));
    }

    private static String join(String... parts) {
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (out.length() > 0) {
                out.append(" · ");
            }
            out.append(part);
        }
        return out.toString();
    }

    /** Whether two moments fall on the same local day. */
    public static boolean sameDay(long a, long b) {
        Calendar first = Calendar.getInstance();
        first.setTimeInMillis(a);
        Calendar second = Calendar.getInstance();
        second.setTimeInMillis(b);
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
    }
}
