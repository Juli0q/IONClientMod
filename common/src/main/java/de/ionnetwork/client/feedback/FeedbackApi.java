package de.ionnetwork.client.feedback;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.ionnetwork.client.IonCoinsApi;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The ION feedback service (Strapi's {@code /api/dev-feedback}, the same list the website's beta
 * feedback tool writes to), as an ION Client player.
 *
 * <p>Signing in proves the account the way a Minecraft server checks a joining client, so no
 * website account is needed and nobody can write as someone else: Strapi hands out a one-off
 * server id, the {@link Session} tells Mojang the player joins it, Strapi asks Mojang and answers
 * a signed session token, kept in memory for its day.
 *
 * <p>Every call blocks; run them off the render thread ({@link Feedback} does).
 */
public final class FeedbackApi {

    /** What a version gives the API: the account, and Mojang's "join this server id". */
    public interface Session {
        String name();

        /** The account's UUID, undashed or dashed. */
        String uuid();

        /** {@code MinecraftSessionService.joinServer} with the game's own access token. */
        void joinServer(String serverId) throws Exception;
    }

    /** A refusal from the service, with its sentence when it gave one. */
    public static final class Failure extends IOException {
        public final int status;

        Failure(int status, String message) {
            super(message);
            this.status = status;
        }
    }

    private static final int TIMEOUT_MILLIS = 10_000;

    private final Session session;
    private String token;
    private long tokenExpires;

    public FeedbackApi(Session session) {
        this.session = session;
    }

    private static String base() {
        return IonCoinsApi.baseUrl() + "/api/dev-feedback";
    }

    /** Signs in once a day, or again after the service forgot the session. */
    private synchronized String token() throws IOException {
        if (token != null && System.currentTimeMillis() < tokenExpires - 60_000) {
            return token;
        }
        JsonObject challenge = call("POST", base() + "/game/challenge", new JsonObject(), false).getAsJsonObject();
        String serverId = challenge.get("serverId").getAsString();
        try {
            session.joinServer(serverId);
        } catch (Exception e) {
            throw new Failure(401, "Mojang refused the sign-in (" + e.getClass().getSimpleName() + "). Restart the launcher and try again.");
        }
        JsonObject body = new JsonObject();
        body.addProperty("name", session.name());
        body.addProperty("serverId", serverId);
        body.addProperty("uuid", session.uuid());
        JsonObject answer = call("POST", base() + "/game/session", body, false).getAsJsonObject();
        token = answer.get("token").getAsString();
        tokenExpires = answer.get("expires").getAsLong();
        return token;
    }

    private synchronized void forget() {
        token = null;
    }

    /** Sends a comment; answers it as the service stored it. */
    public JsonObject create(JsonObject comment) throws IOException {
        return authed("POST", base(), comment).getAsJsonObject().getAsJsonObject("comment");
    }

    /** Game comments changed after {@code sinceIso} (null: the newest ones), newest first. */
    public List<JsonObject> list(String sinceIso) throws IOException {
        String url = base() + "?kind=game" + (sinceIso == null ? "" : "&since=" + URLEncoder.encode(sinceIso, "UTF-8"));
        JsonArray rows = authed("GET", url, null).getAsJsonObject().getAsJsonArray("comments");
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement row : rows) {
            out.add(row.getAsJsonObject());
        }
        return out;
    }

    /** Every open game comment without its telemetry, for the in-game markers. */
    public List<JsonObject> openLite() throws IOException {
        JsonArray rows = authed("GET", base() + "?kind=game&status=open&lite=1", null).getAsJsonObject().getAsJsonArray("comments");
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement row : rows) {
            out.add(row.getAsJsonObject());
        }
        return out;
    }

    public JsonObject reply(long id, String text) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("body", text);
        return authed("POST", base() + "/" + id + "/replies", body).getAsJsonObject().getAsJsonObject("comment");
    }

    public JsonObject setStatus(long id, String status) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("status", status);
        return authed("POST", base() + "/" + id + "/status", body).getAsJsonObject().getAsJsonObject("comment");
    }

    private JsonElement authed(String method, String url, JsonObject body) throws IOException {
        try {
            return call(method, url, body, true);
        } catch (Failure f) {
            if (f.status != 401) {
                throw f;
            }
            forget();
            return call(method, url, body, true);
        }
    }

    private JsonElement call(String method, String url, JsonObject body, boolean authed) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(TIMEOUT_MILLIS);
        connection.setReadTimeout(TIMEOUT_MILLIS);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("User-Agent", "IONClient-Feedback");
        if (authed) {
            connection.setRequestProperty("X-Game-Session", token());
        }
        if (body != null) {
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setFixedLengthStreamingMode(bytes.length);
            try (OutputStream out = connection.getOutputStream()) {
                out.write(bytes);
            }
        }
        int status = connection.getResponseCode();
        String text = read(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
        connection.disconnect();
        if (status >= 400) {
            String message = "The feedback service answered " + status + ".";
            try {
                JsonElement error = new JsonParser().parse(text).getAsJsonObject().get("error");
                if (error != null && error.isJsonPrimitive()) {
                    message = error.getAsString();
                }
            } catch (RuntimeException ignored) {
                // Not JSON: keep the status line.
            }
            throw new Failure(status, message);
        }
        return text.isEmpty() ? new JsonObject() : new JsonParser().parse(text);
    }

    private static String read(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            StringBuilder out = new StringBuilder();
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) >= 0) {
                out.append(buffer, 0, read);
            }
            return out.toString();
        }
    }
}
