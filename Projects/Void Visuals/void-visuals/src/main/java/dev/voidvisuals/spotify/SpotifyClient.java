package dev.voidvisuals.spotify;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import dev.voidvisuals.VoidVisuals;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Spotify Web API access for the Spotify module. Linking uses the Authorization Code flow with PKCE,
 * so only a client ID is needed (no secret): the browser opens Spotify's login page and Spotify
 * redirects back to a one-shot server on 127.0.0.1. The refresh token is kept in
 * {@code config/voidvisuals/spotify.json}; access tokens stay in memory.
 *
 * <p>All network work runs on one background thread; results come back through callbacks that
 * the caller hands to the game thread.
 */
public final class SpotifyClient {
    public static final int PORT = 43821;
    public static final String REDIRECT_URI = "http://127.0.0.1:" + PORT + "/callback";
    private static final String SCOPES = "user-read-currently-playing user-read-playback-state user-modify-playback-state";
    private static final String ACCOUNTS = "https://accounts.spotify.com";
    private static final String API = "https://api.spotify.com/v1";

    /** What the HUD shows. {@code fetchedAt} anchors the locally advanced progress. */
    public record Track(String id, String title, String artist, String album, String artUrl, long progressMs,
                        long durationMs, boolean playing, long fetchedAt) {
    }

    /** Result of a poll: a track, nothing playing ({@code track == null}), or an error. */
    public record Poll(Track track, Status status, long retryAfterMs) {
    }

    public enum Status { OK, NOTHING, NOT_LINKED, UNAUTHORIZED, RATE_LIMITED, OFFLINE, ERROR }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "VoidVisuals Spotify");
        t.setDaemon(true);
        return t;
    });
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("spotify.json");

    private volatile String clientId = "";
    private volatile String refreshToken;
    private volatile String accessToken;
    private volatile long accessExpiresAt;
    private HttpServer callbackServer;

    public SpotifyClient() {
        load();
    }

    public boolean linked() {
        return refreshToken != null && !refreshToken.isEmpty();
    }

    public String clientId() {
        return clientId;
    }

    public void setClientId(String id) {
        String clean = id == null ? "" : id.trim();
        if (!clean.equals(clientId)) {
            clientId = clean;
            save();
        }
    }

    // ---- Linking -------------------------------------------------------------------------------

    /**
     * Opens the browser at Spotify's consent page and waits (up to 5 minutes) for the redirect.
     * {@code done} receives null on success, or a short reason.
     */
    public synchronized void link(Consumer<String> done) {
        if (clientId.isEmpty()) {
            done.accept("Paste your Spotify Client ID first (see README)");
            return;
        }
        stopCallbackServer();
        String verifier = randomUrlSafe(64);
        String state = randomUrlSafe(16);
        String challenge;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception ex) {
            done.accept("SHA-256 unavailable");
            return;
        }
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), PORT), 0);
            server.createContext("/callback", exchange -> {
                Map<String, String> q = query(exchange.getRequestURI().getRawQuery());
                boolean ok = state.equals(q.get("state")) && q.containsKey("code");
                String body = ok
                        ? "<h2>Spotify linked to Void Visuals.</h2><p>You can close this tab and go back to Minecraft.</p>"
                        : "<h2>Linking failed.</h2><p>" + escape(q.getOrDefault("error", "unexpected response")) + "</p>";
                byte[] bytes = ("<!DOCTYPE html><html><body style=\"font-family:sans-serif;background:#111;color:#eee;padding:40px\">"
                        + body + "</body></html>").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(bytes);
                }
                worker.execute(this::stopCallbackServer);
                if (ok) {
                    worker.execute(() -> done.accept(exchangeCode(q.get("code"), verifier)));
                } else {
                    done.accept("Spotify said: " + q.getOrDefault("error", "no code"));
                }
            });
            server.start();
            callbackServer = server;
        } catch (IOException ex) {
            done.accept("Port " + PORT + " is busy; close whatever uses it and try again");
            return;
        }
        String url = ACCOUNTS + "/authorize?response_type=code"
                + "&client_id=" + enc(clientId)
                + "&redirect_uri=" + enc(REDIRECT_URI)
                + "&code_challenge_method=S256&code_challenge=" + enc(challenge)
                + "&scope=" + enc(SCOPES)
                + "&state=" + enc(state);
        Util.getOperatingSystem().open(URI.create(url));
        // Give up after 5 minutes so the port isn't held forever.
        CompletableFuture.delayedExecutor(5, java.util.concurrent.TimeUnit.MINUTES, worker).execute(() -> {
            synchronized (this) {
                if (callbackServer != null) {
                    stopCallbackServer();
                }
            }
        });
    }

    public void unlink() {
        refreshToken = null;
        accessToken = null;
        accessExpiresAt = 0L;
        save();
    }

    private synchronized void stopCallbackServer() {
        if (callbackServer != null) {
            callbackServer.stop(0);
            callbackServer = null;
        }
    }

    private String exchangeCode(String code, String verifier) {
        try {
            JsonObject json = postForm(ACCOUNTS + "/api/token", Map.of(
                    "grant_type", "authorization_code",
                    "code", code,
                    "redirect_uri", REDIRECT_URI,
                    "client_id", clientId,
                    "code_verifier", verifier));
            if (json == null || !json.has("access_token")) {
                return "Spotify didn't return a token";
            }
            takeTokens(json);
            return null;
        } catch (IOException ex) {
            return "Couldn't reach Spotify";
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "Interrupted";
        }
    }

    private void takeTokens(JsonObject json) {
        accessToken = json.get("access_token").getAsString();
        accessExpiresAt = System.currentTimeMillis() + json.get("expires_in").getAsLong() * 1000L - 30_000L;
        if (json.has("refresh_token")) {
            refreshToken = json.get("refresh_token").getAsString();
        }
        save();
    }

    /** Refreshes the access token if needed. Returns false when the link is gone. */
    private boolean ensureToken() throws IOException, InterruptedException {
        if (accessToken != null && System.currentTimeMillis() < accessExpiresAt) {
            return true;
        }
        if (!linked() || clientId.isEmpty()) {
            return false;
        }
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(ACCOUNTS + "/api/token"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(Map.of(
                        "grant_type", "refresh_token",
                        "refresh_token", refreshToken,
                        "client_id", clientId))))
                .build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() == 400 || res.statusCode() == 401) {
            // Revoked or the client ID changed: the user has to link again.
            VoidVisuals.LOGGER.info("Spotify refresh token rejected ({}), unlinking", res.statusCode());
            unlink();
            return false;
        }
        if (res.statusCode() / 100 != 2) {
            throw new IOException("token refresh HTTP " + res.statusCode());
        }
        takeTokens(JsonParser.parseString(res.body()).getAsJsonObject());
        return true;
    }

    // ---- Now playing ---------------------------------------------------------------------------

    public CompletableFuture<Poll> poll() {
        return CompletableFuture.supplyAsync(this::pollNow, worker);
    }

    private Poll pollNow() {
        try {
            if (!ensureToken()) {
                return new Poll(null, Status.NOT_LINKED, 0L);
            }
            HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(API + "/me/player/currently-playing"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            int code = res.statusCode();
            if (code == 204 || (code == 200 && res.body().isBlank())) {
                return new Poll(null, Status.NOTHING, 0L);
            }
            if (code == 401) {
                accessToken = null;
                return new Poll(null, Status.UNAUTHORIZED, 0L);
            }
            if (code == 429) {
                long secs = res.headers().firstValue("Retry-After").map(SpotifyClient::parseLong).orElse(10L);
                return new Poll(null, Status.RATE_LIMITED, Math.max(1L, secs) * 1000L);
            }
            if (code != 200) {
                return new Poll(null, Status.ERROR, 0L);
            }
            return parse(JsonParser.parseString(res.body()).getAsJsonObject());
        } catch (IOException ex) {
            return new Poll(null, Status.OFFLINE, 0L);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return new Poll(null, Status.OFFLINE, 0L);
        } catch (RuntimeException ex) {
            VoidVisuals.LOGGER.warn("Spotify response not understood: {}", ex.toString());
            return new Poll(null, Status.ERROR, 0L);
        }
    }

    static Poll parse(JsonObject json) {
        JsonElement itemEl = json.get("item");
        if (itemEl == null || !itemEl.isJsonObject()) {
            // Ads and some podcasts come without an item.
            return new Poll(null, Status.NOTHING, 0L);
        }
        JsonObject item = itemEl.getAsJsonObject();
        String title = str(item, "name");
        StringBuilder artists = new StringBuilder();
        if (item.has("artists") && item.get("artists").isJsonArray()) {
            for (JsonElement a : item.getAsJsonArray("artists")) {
                if (artists.length() > 0) {
                    artists.append(", ");
                }
                artists.append(str(a.getAsJsonObject(), "name"));
            }
        } else if (item.has("show") && item.get("show").isJsonObject()) {
            artists.append(str(item.getAsJsonObject("show"), "name")); // podcast episode
        }
        String album = "";
        String art = null;
        JsonArray images = null;
        if (item.has("album") && item.get("album").isJsonObject()) {
            JsonObject al = item.getAsJsonObject("album");
            album = str(al, "name");
            images = al.has("images") && al.get("images").isJsonArray() ? al.getAsJsonArray("images") : null;
        } else if (item.has("images") && item.get("images").isJsonArray()) {
            images = item.getAsJsonArray("images");
        }
        if (images != null) {
            // Smallest image that is still at least 64 px; Spotify lists them largest first.
            for (JsonElement im : images) {
                JsonObject o = im.getAsJsonObject();
                int w = o.has("width") && !o.get("width").isJsonNull() ? o.get("width").getAsInt() : 0;
                if (art == null || w >= 64) {
                    art = str(o, "url");
                }
            }
        }
        long progress = json.has("progress_ms") && !json.get("progress_ms").isJsonNull() ? json.get("progress_ms").getAsLong() : 0L;
        long duration = item.has("duration_ms") ? item.get("duration_ms").getAsLong() : 0L;
        boolean playing = json.has("is_playing") && json.get("is_playing").getAsBoolean();
        Track t = new Track(str(item, "id"), title, artists.toString(), album, art, progress, duration, playing,
                System.currentTimeMillis());
        return new Poll(t, Status.OK, 0L);
    }

    // ---- Controls (need Spotify Premium) -------------------------------------------------------

    public enum Command { PLAY, PAUSE, NEXT, PREVIOUS }

    /** Sends a playback command. {@code done} gets null on success or a short reason. */
    public void command(Command cmd, Consumer<String> done) {
        worker.execute(() -> {
            try {
                if (!ensureToken()) {
                    done.accept("Spotify isn't linked");
                    return;
                }
                HttpRequest.Builder b = HttpRequest.newBuilder().timeout(Duration.ofSeconds(10))
                        .header("Authorization", "Bearer " + accessToken);
                switch (cmd) {
                    case PLAY -> b.uri(URI.create(API + "/me/player/play")).PUT(HttpRequest.BodyPublishers.noBody());
                    case PAUSE -> b.uri(URI.create(API + "/me/player/pause")).PUT(HttpRequest.BodyPublishers.noBody());
                    case NEXT -> b.uri(URI.create(API + "/me/player/next")).POST(HttpRequest.BodyPublishers.noBody());
                    case PREVIOUS -> b.uri(URI.create(API + "/me/player/previous")).POST(HttpRequest.BodyPublishers.noBody());
                }
                int code = http.send(b.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
                if (code / 100 == 2) {
                    done.accept(null);
                } else if (code == 403) {
                    done.accept("Controls need Spotify Premium");
                } else if (code == 404) {
                    done.accept("No active Spotify device");
                } else {
                    done.accept("Spotify returned " + code);
                }
            } catch (IOException ex) {
                done.accept("Couldn't reach Spotify");
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        });
    }

    // ---- Album art -----------------------------------------------------------------------------

    /** Downloads image bytes on the worker thread (the caller caches and decodes them). */
    public CompletableFuture<byte[]> download(String url) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpResponse<byte[]> res = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                        .GET().build(), HttpResponse.BodyHandlers.ofByteArray());
                return res.statusCode() == 200 ? res.body() : null;
            } catch (IOException ex) {
                return null;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return null;
            }
        }, worker);
    }

    // ---- Storage and helpers -------------------------------------------------------------------

    private void load() {
        try {
            if (Files.isRegularFile(file)) {
                JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                clientId = o.has("clientId") ? o.get("clientId").getAsString() : "";
                refreshToken = o.has("refreshToken") ? o.get("refreshToken").getAsString() : null;
            }
        } catch (Exception ex) {
            VoidVisuals.LOGGER.warn("Could not read spotify.json: {}", ex.toString());
        }
    }

    private synchronized void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("clientId", clientId);
            if (refreshToken != null) {
                o.addProperty("refreshToken", refreshToken);
            }
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling("spotify.json.tmp");
            Files.writeString(tmp, o.toString());
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            VoidVisuals.LOGGER.warn("Could not save spotify.json: {}", ex.toString());
        }
    }

    private JsonObject postForm(String url, Map<String, String> fields) throws IOException, InterruptedException {
        HttpResponse<String> res = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(fields))).build(), HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() / 100 != 2) {
            VoidVisuals.LOGGER.warn("Spotify token request failed: HTTP {}", res.statusCode());
            return null;
        }
        return JsonParser.parseString(res.body()).getAsJsonObject();
    }

    private static String form(Map<String, String> fields) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : fields.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(enc(e.getKey())).append('=').append(enc(e.getValue()));
        }
        return sb.toString();
    }

    private static Map<String, String> query(String raw) {
        Map<String, String> out = new HashMap<>();
        if (raw == null) {
            return out;
        }
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                out.put(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                        URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
            }
        }
        return out;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String randomUrlSafe(int bytes) {
        byte[] b = new byte[bytes];
        new SecureRandom().nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s.trim());
        } catch (NumberFormatException ex) {
            return 10L;
        }
    }
}
