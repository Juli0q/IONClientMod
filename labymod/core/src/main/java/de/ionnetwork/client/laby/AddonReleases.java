package de.ionnetwork.client.laby;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * The addon version ION Launcher would install, from IONClientMod's GitHub releases.
 *
 * <p>Follows the launcher's rules (labymod.js, pickRelease) for a player without beta versions:
 * the newest stable release that carries the addon, or the newest pre-release while no stable one
 * does. So the notice never names a version the launcher would not install.
 */
final class AddonReleases {

  private static final String RELEASES =
      "https://api.github.com/repos/Juli0q/IONClientMod/releases?per_page=20";
  private static final Pattern ASSET =
      Pattern.compile("ionclient-.+-labymod\\.jar", Pattern.CASE_INSENSITIVE);
  private static final int TIMEOUT_MILLIS = 8000;

  private AddonReleases() {
  }

  /** The version to install, or null when no release carries the addon. */
  static String latest() throws IOException {
    HttpURLConnection connection = (HttpURLConnection) new URL(RELEASES).openConnection();
    try {
      connection.setConnectTimeout(TIMEOUT_MILLIS);
      connection.setReadTimeout(TIMEOUT_MILLIS);
      connection.setRequestProperty("Accept", "application/vnd.github+json");
      connection.setRequestProperty("User-Agent", "IONClient");
      int status = connection.getResponseCode();
      if (status != 200) {
        throw new IOException("GitHub answered " + status);
      }
      try (Reader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
        return pick(new JsonParser().parse(reader).getAsJsonArray());
      }
    } finally {
      connection.disconnect();
    }
  }

  /** Picks from GitHub's list, newest first. */
  static String pick(JsonArray releases) {
    String prerelease = null;
    for (JsonElement element : releases) {
      JsonObject release = element.getAsJsonObject();
      if (release.get("draft").getAsBoolean() || !carriesAddon(release)) {
        continue;
      }
      String version = release.get("tag_name").getAsString().replaceFirst("^v", "");
      if (!release.get("prerelease").getAsBoolean()) {
        return version;
      }
      if (prerelease == null) {
        prerelease = version;
      }
    }
    return prerelease;
  }

  private static boolean carriesAddon(JsonObject release) {
    for (JsonElement asset : release.getAsJsonArray("assets")) {
      if (ASSET.matcher(asset.getAsJsonObject().get("name").getAsString()).matches()) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether {@code latest} is newer than {@code installed}, for versions like 1.2.0 and
   * 1.2.0-beta.10; a release is newer than its own pre-releases. False when either can't be read.
   */
  static boolean isNewer(String latest, String installed) {
    try {
      String[] a = latest.split("-", 2);
      String[] b = installed.split("-", 2);
      int core = compareNumbers(a[0], b[0]);
      if (core != 0) {
        return core > 0;
      }
      if (a.length == 1 || b.length == 1) {
        return a.length < b.length;
      }
      return comparePrerelease(a[1], b[1]) > 0;
    } catch (RuntimeException e) {
      return false;
    }
  }

  private static int compareNumbers(String a, String b) {
    String[] left = a.split("\\.");
    String[] right = b.split("\\.");
    for (int i = 0; i < Math.max(left.length, right.length); i++) {
      int l = i < left.length ? Integer.parseInt(left[i]) : 0;
      int r = i < right.length ? Integer.parseInt(right[i]) : 0;
      if (l != r) {
        return Integer.compare(l, r);
      }
    }
    return 0;
  }

  private static int comparePrerelease(String a, String b) {
    String[] left = a.split("\\.");
    String[] right = b.split("\\.");
    for (int i = 0; i < Math.min(left.length, right.length); i++) {
      boolean numbers = left[i].matches("\\d+") && right[i].matches("\\d+");
      int order = numbers
          ? Integer.compare(Integer.parseInt(left[i]), Integer.parseInt(right[i]))
          : left[i].compareTo(right[i]);
      if (order != 0) {
        return order;
      }
    }
    return Integer.compare(left.length, right.length);
  }
}
