package dev.voidvisuals.sync;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.cosmetic.Emotes;
import dev.voidvisuals.cosmetic.Look;
import dev.voidvisuals.cosmetic.Looks;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shares your look and emotes through a Dune Client cosmetics server (see {@code server/README.md})
 * and fetches other players' looks, so mod users see each other's cosmetics on any Minecraft server.
 *
 * <p>Everything runs off the render thread: the client tick only decides what to ask for (once a
 * second), requests go out on a small background pool, and answers are applied on the main thread.
 * Looks are cached per UUID; players without a look are remembered too, so they are not asked for
 * again and again. When the server cannot be reached, requests back off (2 s up to 5 min) and the
 * cached looks stay. Your account's access token only ever goes to Mojang (the same check a
 * Minecraft server does); the cosmetics server receives your UUID, your look, your emotes and the
 * UUIDs of players you want looks for.
 */
public final class CosmeticSync {
    private static final CosmeticSync INSTANCE = new CosmeticSync();
    private static final long LOOK_TTL = 120_000L;
    private static final long MISS_TTL = 120_000L;
    private static final long FORGET_AFTER = 600_000L;
    private static final long PUBLISH_DELAY = 1_500L;
    private static final int MAX_BATCH = 100;
    /** Free hosting puts a server to sleep after about 15 minutes without requests; the open stream may not count. */
    private static final int KEEP_AWAKE_TICKS = 20 * 60 * 10;

    private record Entry(Look look, long fetched, long seen) {
        Entry seenAt(long now) {
            return new Entry(look, fetched, now);
        }
    }

    private final ExecutorService pool = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "VV Cosmetic Sync");
        t.setDaemon(true);
        return t;
    });
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .executor(pool)
            .build();
    private final Map<UUID, Entry> cache = new ConcurrentHashMap<>();
    private final Set<UUID> inFlight = ConcurrentHashMap.newKeySet();

    /** Server base URL in use, or null while sync is off. */
    private volatile String base;
    private volatile String token;
    private volatile long tokenExpires;
    private volatile long backoffUntil;
    private volatile int failures;
    private volatile boolean connected;
    private volatile boolean eventsOpen;
    private volatile String status = "Off";
    private CompletableFuture<String> signIn;
    private Thread events;

    private String published;
    private String pending;
    private long pendingSince;
    private boolean publishing;
    private int ticks;
    private long publishRetryAt;
    /** Why your look could not be shared (the server is reachable), or null. */
    private volatile String shareProblem;

    private CosmeticSync() {
    }

    public static CosmeticSync get() {
        return INSTANCE;
    }

    public static void init() {
        Looks.setRemote(INSTANCE::lookOf);
    }

    /** A short line for the menu: off, connected, or offline and retrying. */
    public String status() {
        return status;
    }

    public boolean active() {
        return base != null;
    }

    /** Players currently showing a look from the server. */
    public int lookCount() {
        int n = 0;
        for (Entry e : cache.values()) {
            if (e.look() != null) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ render thread

    /** Another player's look, or null. Called while rendering, so it only reads the cache. */
    public Look lookOf(UUID id) {
        if (base == null) {
            return null;
        }
        Entry e = cache.get(id);
        return e == null ? null : e.look();
    }

    /** Called every client tick. */
    public void tick(MinecraftClient client) {
        String url = wantedUrl();
        if (!java.util.Objects.equals(url, base)) {
            switchTo(url);
        }
        if (url == null || ++ticks % 20 != 0) {
            return;
        }
        long now = System.currentTimeMillis();
        if (events == null) {
            startEvents();
        }
        if (now < backoffUntil) {
            status = "Offline · retrying in " + Math.max(1, (backoffUntil - now + 999) / 1000) + "s";
            return;
        }
        if (client.world != null && client.player != null) {
            fetchMissing(client, now);
        }
        publishIfChanged(client, now);
        if (ticks % KEEP_AWAKE_TICKS == 0) {
            send(HttpRequest.newBuilder(URI.create(url + "/v1/health")).GET(), url);
        }
        if (ticks % 600 == 0) {
            cache.entrySet().removeIf(e -> now - e.getValue().seen() > FORGET_AFTER);
        }
    }

    private static String wantedUrl() {
        var m = Modules.COSMETICS;
        if (!m.isEnabled() || !m.sync.get()) {
            return null;
        }
        String url = m.server.get().trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        if (!(url.startsWith("http://") || url.startsWith("https://")) || url.length() < 10) {
            return null;
        }
        return url;
    }

    private void switchTo(String url) {
        String oldBase = base;
        String oldToken = token;
        if (oldBase != null && oldToken != null && url == null) {
            // Turning sync off removes your look from the server (best effort).
            send(HttpRequest.newBuilder(URI.create(oldBase + "/v1/look")).DELETE()
                    .header("Authorization", "Bearer " + oldToken), oldBase);
        }
        base = url;
        token = null;
        tokenExpires = 0L;
        signIn = null;
        failures = 0;
        backoffUntil = 0L;
        connected = false;
        published = null;
        pending = null;
        publishRetryAt = 0L;
        shareProblem = null;
        cache.clear();
        inFlight.clear();
        Emotes.clearRemote();
        status = url == null ? "Off" : "Connecting…";
    }

    private void fetchMissing(MinecraftClient client, long now) {
        List<UUID> want = new ArrayList<>();
        UUID self = client.player.getUuid();
        for (AbstractClientPlayerEntity p : client.world.getPlayers()) {
            UUID id = p.getUuid();
            if (id.equals(self)) {
                continue;
            }
            Entry e = cache.get(id);
            if (e != null) {
                cache.put(id, e.seenAt(now));
            }
            long ttl = e == null ? 0L : e.look() == null ? MISS_TTL : LOOK_TTL;
            if ((e == null || now - e.fetched() > ttl) && !inFlight.contains(id) && want.size() < MAX_BATCH) {
                want.add(id);
            }
        }
        if (want.isEmpty()) {
            return;
        }
        inFlight.addAll(want);
        StringBuilder ids = new StringBuilder();
        for (UUID id : want) {
            ids.append(ids.isEmpty() ? "" : ",").append(id);
        }
        String from = base;
        HttpRequest req = HttpRequest.newBuilder(URI.create(from + "/v1/looks?ids=" + ids))
                .timeout(Duration.ofSeconds(6)).GET().build();
        http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((res, err) -> {
            if (err != null || res.statusCode() != 200) {
                inFlight.removeAll(want);
                failed(from, err != null ? "unreachable" : "HTTP " + res.statusCode());
                return;
            }
            JsonObject looks;
            try {
                looks = JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonObject("looks");
            } catch (RuntimeException ex) {
                inFlight.removeAll(want);
                failed(from, "bad answer");
                return;
            }
            ok(from);
            MinecraftClient.getInstance().execute(() -> {
                inFlight.removeAll(want);
                if (!from.equals(base)) {
                    return;
                }
                long t = System.currentTimeMillis();
                for (UUID id : want) {
                    JsonElement entry = looks == null ? null : looks.get(id.toString());
                    Look look = null;
                    if (entry != null && entry.isJsonObject() && entry.getAsJsonObject().get("look") instanceof JsonObject lo) {
                        look = LookCodec.decode(lo);
                    }
                    cache.put(id, new Entry(look, t, t));
                }
            });
        });
    }

    private void publishIfChanged(MinecraftClient client, long now) {
        if (client.getSession().getUuidOrNull() == null) {
            return;
        }
        String json = LookCodec.encodeLocal().toString();
        if (json.equals(published)) {
            pending = null;
            return;
        }
        if (!json.equals(pending)) {
            // Wait until you stop clicking through the wardrobe before sending.
            pending = json;
            pendingSince = published == null ? now - PUBLISH_DELAY : now;
            return;
        }
        if (publishing || now - pendingSince < PUBLISH_DELAY || now < publishRetryAt) {
            return;
        }
        publishing = true;
        String from = base;
        authed(from, t -> HttpRequest.newBuilder(URI.create(from + "/v1/look"))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(json)))
                .whenComplete((res, err) -> MinecraftClient.getInstance().execute(() -> {
                    publishing = false;
                    if (!from.equals(base)) {
                        return;
                    }
                    if (err == null && res.statusCode() == 200) {
                        shareProblem = null;
                        published = json;
                        ok(from);
                    } else if (err != null && unreachable(err)) {
                        failed(from, reason(err));
                    } else {
                        // Reachable but refused (sign-in or a bad look): keep showing others, retry later.
                        if (res != null && res.statusCode() == 401) {
                            token = null;
                        }
                        publishRetryAt = System.currentTimeMillis() + 60_000L;
                        shareProblem = err != null ? reason(err) : "HTTP " + res.statusCode();
                        VoidVisuals.LOGGER.info("Cosmetics server refused your look: {}", shareProblem);
                    }
                }));
    }

    /** Tells other mod users which emote you play (null = stopped). */
    public void sendEmote(Emotes.Emote emote) {
        String from = base;
        if (from == null || System.currentTimeMillis() < backoffUntil) {
            return;
        }
        JsonObject body = new JsonObject();
        body.addProperty("emote", emote == null ? null : emote.name());
        authed(from, t -> HttpRequest.newBuilder(URI.create(from + "/v1/emote"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())));
    }

    /**
     * Sends a signed-in request. A 401 means the server forgot the token (it restarted), so the
     * request is sent once more after signing in again.
     */
    private CompletableFuture<HttpResponse<String>> authed(String from, java.util.function.Function<String, HttpRequest.Builder> request) {
        return send(from, request, true);
    }

    private CompletableFuture<HttpResponse<String>> send(String from, java.util.function.Function<String, HttpRequest.Builder> request, boolean retry) {
        return signedIn(from).thenCompose(t -> http.sendAsync(request.apply(t)
                        .timeout(Duration.ofSeconds(6))
                        .header("Authorization", "Bearer " + t).build(), HttpResponse.BodyHandlers.ofString())
                .thenCompose(res -> {
                    if (res.statusCode() != 401 || !retry) {
                        return CompletableFuture.completedFuture(res);
                    }
                    synchronized (this) {
                        if (t.equals(token)) {
                            token = null;
                        }
                    }
                    return send(from, request, false);
                }));
    }

    // ------------------------------------------------------------------ sign-in

    /**
     * A token for the server. The server hands out a random id, the game tells Mojang it joins that
     * id (as when joining any online-mode server), and the server asks Mojang to confirm it. Servers
     * in "none" auth mode skip the Mojang step.
     */
    private synchronized CompletableFuture<String> signedIn(String from) {
        if (token != null && System.currentTimeMillis() < tokenExpires) {
            return CompletableFuture.completedFuture(token);
        }
        if (signIn != null && !signIn.isDone()) {
            return signIn;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        UUID me = client.getSession().getUuidOrNull();
        String access = client.getSession().getAccessToken();
        if (me == null) {
            return CompletableFuture.failedFuture(new IllegalStateException("no account"));
        }
        JsonObject hello = new JsonObject();
        hello.addProperty("uuid", me.toString());
        signIn = postJson(from + "/v1/auth/challenge", hello).thenApplyAsync(ch -> {
            String serverId = ch.get("serverId").getAsString();
            if (!"none".equals(ch.has("auth") ? ch.get("auth").getAsString() : "mojang")) {
                try {
                    client.getApiServices().sessionService().joinServer(me, access, serverId);
                } catch (Exception e) {
                    throw new IllegalStateException("Mojang sign-in failed", e);
                }
            }
            return serverId;
        }, pool).thenCompose(serverId -> {
            JsonObject verify = new JsonObject();
            verify.addProperty("uuid", me.toString());
            verify.addProperty("serverId", serverId);
            return postJson(from + "/v1/auth/verify", verify);
        }).thenApply(res -> {
            String t = res.get("token").getAsString();
            long ttl = res.has("expiresIn") ? res.get("expiresIn").getAsLong() * 1000L : 3_600_000L;
            if (from.equals(base)) {
                token = t;
                tokenExpires = System.currentTimeMillis() + ttl - 60_000L;
            }
            return t;
        });
        return signIn;
    }

    private CompletableFuture<JsonObject> postJson(String url, JsonObject body) {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return http.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(res -> {
            if (res.statusCode() != 200) {
                throw new IllegalStateException(res.statusCode() == 403 ? "server could not verify your account" : "HTTP " + res.statusCode());
            }
            return JsonParser.parseString(res.body()).getAsJsonObject();
        });
    }

    private void send(HttpRequest.Builder req, String from) {
        http.sendAsync(req.timeout(Duration.ofSeconds(6)).build(), HttpResponse.BodyHandlers.discarding());
    }

    // ------------------------------------------------------------------ live events

    /** One daemon thread keeps a server-sent-events stream open for emotes and look changes. */
    private void startEvents() {
        events = new Thread(this::eventLoop, "VV Cosmetic Events");
        events.setDaemon(true);
        events.start();
    }

    private void eventLoop() {
        String last = null;
        while (true) {
            String from = base;
            if (from == null || System.currentTimeMillis() < backoffUntil) {
                sleep(1000L);
                continue;
            }
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) URI.create(from + "/v1/events").toURL().openConnection();
                c.setConnectTimeout(4000);
                c.setReadTimeout(45_000); // The server pings every 15 s.
                c.setRequestProperty("Accept", "text/event-stream");
                if (c.getResponseCode() != 200) {
                    throw new IOException("HTTP " + c.getResponseCode());
                }
                eventsOpen = true;
                ok(from);
                if (from.equals(last)) {
                    // Reconnected: the server may have restarted without its stored looks, so send yours again.
                    MinecraftClient.getInstance().execute(() -> {
                        if (from.equals(base)) {
                            published = null;
                        }
                    });
                }
                last = from;
                try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null && from.equals(base)) {
                        if (line.startsWith("data:")) {
                            onEvent(line.substring(5).trim());
                        }
                    }
                }
            } catch (IOException | RuntimeException e) {
                failed(from, "events: " + reason(e));
            } finally {
                eventsOpen = false;
                if (c != null) {
                    c.disconnect();
                }
            }
            sleep(2000L);
        }
    }

    private void onEvent(String data) {
        JsonObject e;
        UUID id;
        try {
            e = JsonParser.parseString(data).getAsJsonObject();
            id = UUID.fromString(e.get("uuid").getAsString());
        } catch (RuntimeException ex) {
            return;
        }
        String type = e.has("type") ? e.get("type").getAsString() : "";
        if (type.equals("look")) {
            // Fetch it again on the next round (only players near you are in the cache).
            cache.computeIfPresent(id, (k, old) -> new Entry(old.look(), 0L, old.seen()));
        } else if (type.equals("emote")) {
            Emotes.Emote emote = e.get("emote") == null || e.get("emote").isJsonNull()
                    ? null : Emotes.Emote.byName(e.get("emote").getAsString());
            MinecraftClient.getInstance().execute(() -> Emotes.playRemote(id, emote));
        }
    }

    // ------------------------------------------------------------------ health

    private void ok(String from) {
        if (!from.equals(base)) {
            return;
        }
        failures = 0;
        connected = true;
        status = shareProblem != null ? "Connected · not sharing (" + shareProblem + ")"
                : eventsOpen ? "Connected · live" : "Connected";
    }

    private static boolean unreachable(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) {
            if (c instanceof IOException) {
                return true;
            }
        }
        return false;
    }

    private void failed(String from, String why) {
        if (!from.equals(base)) {
            return;
        }
        int n = Math.min(failures + 1, 8);
        failures = n;
        connected = false;
        backoffUntil = System.currentTimeMillis() + Math.min(300_000L, 1000L << n);
        status = "Offline (" + why + ")";
        if (n == 1) {
            VoidVisuals.LOGGER.info("Cosmetics server {} not reachable: {}", from, why);
        }
    }

    private static String reason(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null && c != c.getCause()) {
            c = c.getCause();
        }
        String m = c.getMessage();
        return m == null || m.isBlank() ? c.getClass().getSimpleName() : m;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
