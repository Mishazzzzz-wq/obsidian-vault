package dev.voidvisuals.nameswitch;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.JsonFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;

/**
 * Wear another player's skin (and cape) on your own client ({@link OtherPlayers} does it for others). Looks names up with the Mojang API
 * ({@link SkinFetcher}), caches profiles and PNGs under config/voidvisuals/nameswitch/cache/, and
 * keeps a history and favorites in config/voidvisuals/nameswitch.json. Nothing is sent to the
 * server you play on: only your screen changes.
 */
public final class Nameswitch {
    /** A looked-up player, as stored in the cache and the history. */
    public record Entry(String name, String uuid, boolean slim, boolean hasSkin, boolean hasCape, long fetchedAt) {
        public String key() {
            return name.toLowerCase(Locale.ROOT);
        }
    }

    private static final Nameswitch INSTANCE = new Nameswitch();
    /** Re-fetch a cached profile after this long, if Mojang is reachable. */
    private static final long FRESH_MS = 6L * 60 * 60 * 1000;
    private static final int HISTORY_MAX = 24;

    private final Path root = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals");
    private final Path file = root.resolve("nameswitch.json");
    private final Path cacheDir = root.resolve("nameswitch").resolve("cache");
    private final List<Entry> history = new ArrayList<>();
    private final Set<String> favorites = new LinkedHashSet<>();
    private final Map<String, SkinTextures> loadedSkins = new HashMap<>();
    private Entry active;
    private SkinTextures activeSkin;
    private String pendingRestore;
    public boolean showName;
    private boolean busy;
    private String status = "";
    private boolean statusError;
    private long backoffUntil;
    private long backoffMs = 30_000L;
    private boolean loaded;

    public static Nameswitch get() {
        INSTANCE.ensureLoaded();
        return INSTANCE;
    }

    // ------------------------------------------------------------------ queries

    public Entry active() {
        return active;
    }

    /** The skin to show on your own player, or null to keep your own. */
    public SkinTextures skinOverride() {
        return activeSkin;
    }

    /** The name to show locally on your nametag and in the tab list, or null. */
    public String nameOverride() {
        return active != null && showName ? active.name() : null;
    }

    public boolean busy() {
        return busy;
    }

    public String status() {
        return status;
    }

    public boolean statusError() {
        return statusError;
    }

    public List<Entry> history() {
        return history;
    }

    public boolean isFavorite(Entry e) {
        return favorites.contains(e.key());
    }

    public void toggleFavorite(Entry e) {
        if (!favorites.remove(e.key())) {
            favorites.add(e.key());
        }
        save();
    }

    public void forget(Entry e) {
        history.removeIf(h -> h.key().equals(e.key()));
        favorites.remove(e.key());
        save();
    }

    /** Skin textures for a history entry (loaded from the disk cache on first use), for head icons. */
    public SkinTextures skinFor(Entry e) {
        SkinTextures s = loadedSkins.get(e.key());
        if (s == null && !loadedSkins.containsKey(e.key())) {
            s = loadFromCache(e);
            loadedSkins.put(e.key(), s);
        }
        return s;
    }

    /** The skin of a player looked up before, by name, or null when there is no saved copy. */
    public SkinTextures savedSkin(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (!loadedSkins.containsKey(key)) {
            Entry e = readCacheEntry(name);
            loadedSkins.put(key, e == null ? null : loadFromCache(e));
        }
        return loadedSkins.get(key);
    }

    // ------------------------------------------------------------------ actions

    public void reset() {
        active = null;
        activeSkin = null;
        setStatus("Back to your own skin", false);
        save();
    }

    /** Looks up a name and wears its skin. */
    public void apply(String rawName) {
        String name = rawName.trim();
        if (busy) {
            return;
        }
        setStatus("Looking up " + name + "…", false);
        lookup(name, (e, note) -> wear(e, "Wearing " + e.name() + (note.isEmpty() ? "" : " · " + note)), error -> setStatus(error, true));
    }

    /**
     * Finds a player's skin and saves it. Uses the saved copy when it is fresh or Mojang can't be reached.
     * {@code found} gets the player and a note on where the skin came from (may be empty), {@code failed} the
     * reason. One lookup runs at a time.
     */
    public void lookup(String name, BiConsumer<Entry, String> found, Consumer<String> failed) {
        if (busy) {
            failed.accept("Still looking up another name");
            return;
        }
        if (!SkinFetcher.VALID_NAME.matcher(name).matches()) {
            failed.accept("Usernames are 1–16 letters, digits or _");
            return;
        }
        Entry cached = readCacheEntry(name);
        long now = System.currentTimeMillis();
        if (cached != null && now - cached.fetchedAt() < FRESH_MS) {
            deliver(cached, "saved copy", found, failed);
            return;
        }
        if (now < backoffUntil) {
            long secs = (backoffUntil - now + 999) / 1000;
            if (cached != null) {
                deliver(cached, "rate limited, using the saved skin (retry in " + secs + "s)", found, failed);
            } else {
                failed.accept("Mojang is rate limiting, try again in " + secs + "s");
            }
            return;
        }
        busy = true;
        SkinFetcher.fetch(name).whenComplete((fetched, err) -> {
            Entry stored = null;
            if (fetched != null) {
                stored = writeCache(fetched);
            }
            final Entry result = stored;
            MinecraftClient.getInstance().execute(() -> finish(name, cached, result, err, found, failed));
        });
    }

    private void finish(String name, Entry cached, Entry fetched, Throwable err, BiConsumer<Entry, String> found, Consumer<String> failed) {
        busy = false;
        if (fetched != null) {
            backoffMs = 30_000L;
            deliver(fetched, "", found, failed);
            return;
        }
        Throwable cause = err;
        while (cause != null && !(cause instanceof SkinFetcher.FetchException) && cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        SkinFetcher.Failure failure = cause instanceof SkinFetcher.FetchException fe ? fe.failure : SkinFetcher.Failure.BAD_RESPONSE;
        String message = cause instanceof SkinFetcher.FetchException ? cause.getMessage() : "Lookup failed";
        if (failure == SkinFetcher.Failure.RATE_LIMITED) {
            backoffUntil = System.currentTimeMillis() + backoffMs;
            backoffMs = Math.min(backoffMs * 2, 10 * 60_000L);
        }
        if (cached != null && (failure == SkinFetcher.Failure.OFFLINE || failure == SkinFetcher.Failure.RATE_LIMITED
                || failure == SkinFetcher.Failure.BAD_RESPONSE)) {
            deliver(cached, message + ", using the saved skin", found, failed);
            return;
        }
        VoidVisuals.LOGGER.info("Nameswitch lookup for {} failed: {}", name, message);
        failed.accept(message);
    }

    private void deliver(Entry e, String note, BiConsumer<Entry, String> found, Consumer<String> failed) {
        SkinTextures skin = loadFromCache(e);
        if (skin == null) {
            failed.accept("The saved skin for " + e.name() + " could not be read");
            return;
        }
        loadedSkins.put(e.key(), skin);
        if (active != null && active.key().equals(e.key())) {
            activeSkin = skin;
        }
        found.accept(e, note);
    }

    private void wear(Entry e, String message) {
        active = e;
        activeSkin = loadedSkins.get(e.key());
        history.removeIf(h -> h.key().equals(e.key()));
        history.add(0, e);
        while (history.size() > HISTORY_MAX) {
            // Drop the oldest non-favorite.
            int drop = -1;
            for (int i = history.size() - 1; i >= 0; i--) {
                if (!favorites.contains(history.get(i).key())) {
                    drop = i;
                    break;
                }
            }
            history.remove(drop < 0 ? history.size() - 1 : drop);
        }
        setStatus(message, false);
        save();
    }

    private void setStatus(String s, boolean error) {
        status = s;
        statusError = error;
    }

    /** Called every client tick: restores the saved choice once textures can be made. */
    public void tick() {
        if (pendingRestore != null && MinecraftClient.getInstance().getTextureManager() != null) {
            Entry e = readCacheEntry(pendingRestore);
            pendingRestore = null;
            if (e != null) {
                SkinTextures skin = loadFromCache(e);
                if (skin != null) {
                    active = e;
                    activeSkin = skin;
                    loadedSkins.put(e.key(), skin);
                }
            }
        }
    }

    // ------------------------------------------------------------------ cache

    private Path dirFor(String name) {
        return cacheDir.resolve(name.toLowerCase(Locale.ROOT));
    }

    private Entry readCacheEntry(String name) {
        JsonElement json = JsonFiles.read(dirFor(name).resolve("profile.json"));
        if (json == null || !json.isJsonObject()) {
            return null;
        }
        JsonObject o = json.getAsJsonObject();
        try {
            return new Entry(o.get("name").getAsString(), o.get("uuid").getAsString(), o.get("slim").getAsBoolean(),
                    o.get("hasSkin").getAsBoolean(), o.get("hasCape").getAsBoolean(), o.get("fetchedAt").getAsLong());
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** Runs on the HTTP thread: stores the PNGs and the profile, returns the entry. */
    private Entry writeCache(SkinFetcher.Fetched f) {
        Entry e = new Entry(f.name(), f.uuid(), f.slim(), f.skin() != null, f.cape() != null, System.currentTimeMillis());
        Path dir = dirFor(f.name());
        try {
            Files.createDirectories(dir);
            if (f.skin() != null) {
                Files.write(dir.resolve("skin.png"), f.skin());
            } else {
                Files.deleteIfExists(dir.resolve("skin.png"));
            }
            if (f.cape() != null) {
                Files.write(dir.resolve("cape.png"), f.cape());
            } else {
                Files.deleteIfExists(dir.resolve("cape.png"));
            }
        } catch (IOException ex) {
            VoidVisuals.LOGGER.warn("Could not cache skin for {}: {}", f.name(), ex.toString());
        }
        JsonObject o = new JsonObject();
        o.addProperty("name", e.name());
        o.addProperty("uuid", e.uuid());
        o.addProperty("slim", e.slim());
        o.addProperty("hasSkin", e.hasSkin());
        o.addProperty("hasCape", e.hasCape());
        o.addProperty("fetchedAt", e.fetchedAt());
        JsonFiles.write(dir.resolve("profile.json"), o);
        return e;
    }

    /** Registers the cached PNGs as textures (render thread) and builds the skin. */
    private SkinTextures loadFromCache(Entry e) {
        if (!e.hasSkin()) {
            return DefaultSkinHelper.getSkinTextures(parseUuid(e.uuid()));
        }
        Path dir = dirFor(e.name());
        Identifier skinId = register(dir.resolve("skin.png"), e.key(), "skin", true);
        if (skinId == null) {
            return null;
        }
        Identifier capeId = e.hasCape() ? register(dir.resolve("cape.png"), e.key(), "cape", false) : null;
        AssetInfo.TextureAsset body = new AssetInfo.TextureAssetInfo(skinId, skinId);
        AssetInfo.TextureAsset cape = capeId != null ? new AssetInfo.TextureAssetInfo(capeId, capeId) : null;
        return new SkinTextures(body, cape, cape, e.slim() ? PlayerSkinType.SLIM : PlayerSkinType.WIDE, false);
    }

    private static UUID parseUuid(String raw) {
        try {
            String s = raw.contains("-") ? raw : raw.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
            return UUID.fromString(s);
        } catch (RuntimeException ex) {
            return new UUID(0L, 0L);
        }
    }

    private static Identifier register(Path png, String key, String kind, boolean skin) {
        if (!Files.isRegularFile(png)) {
            return null;
        }
        try {
            NativeImage img = NativeImage.read(Files.readAllBytes(png));
            if (skin && img.getHeight() == 32 && img.getWidth() == 64) {
                img = upgradeLegacySkin(img);
            }
            Identifier id = Identifier.of(VoidVisuals.MOD_ID, "nameswitch/" + key.replaceAll("[^a-z0-9_]", "_") + "/" + kind);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id,
                    new NativeImageBackedTexture(() -> "voidvisuals nameswitch " + kind, img));
            return id;
        } catch (IOException | RuntimeException ex) {
            VoidVisuals.LOGGER.warn("Could not load cached {} {}: {}", kind, png, ex.toString());
            return null;
        }
    }

    /** Old 64x32 skins: mirror the right arm and leg into the left-limb slots of a 64x64 skin. */
    private static NativeImage upgradeLegacySkin(NativeImage old) {
        NativeImage img = new NativeImage(64, 64, true);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                img.setColorArgb(x, y, old.getColorArgb(x, y));
            }
        }
        old.close();
        // The same face-by-face copy vanilla does for legacy skins.
        img.copyRect(4, 16, 16, 32, 4, 4, true, false);
        img.copyRect(8, 16, 16, 32, 4, 4, true, false);
        img.copyRect(0, 20, 24, 32, 4, 12, true, false);
        img.copyRect(4, 20, 16, 32, 4, 12, true, false);
        img.copyRect(8, 20, 8, 32, 4, 12, true, false);
        img.copyRect(12, 20, 16, 32, 4, 12, true, false);
        img.copyRect(44, 16, -8, 32, 4, 4, true, false);
        img.copyRect(48, 16, -8, 32, 4, 4, true, false);
        img.copyRect(40, 20, 0, 32, 4, 12, true, false);
        img.copyRect(44, 20, -8, 32, 4, 12, true, false);
        img.copyRect(48, 20, -16, 32, 4, 12, true, false);
        img.copyRect(52, 20, -8, 32, 4, 12, true, false);
        return img;
    }

    // ------------------------------------------------------------------ persistence

    public void save() {
        JsonObject o = new JsonObject();
        if (active != null) {
            o.addProperty("active", active.name());
        }
        o.addProperty("showName", showName);
        JsonArray h = new JsonArray();
        for (Entry e : history) {
            h.add(e.name());
        }
        o.add("history", h);
        JsonArray f = new JsonArray();
        favorites.forEach(f::add);
        o.add("favorites", f);
        JsonFiles.write(file, o);
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        JsonElement json = JsonFiles.read(file);
        if (json == null || !json.isJsonObject()) {
            return;
        }
        JsonObject o = json.getAsJsonObject();
        if (o.has("showName")) {
            showName = o.get("showName").getAsBoolean();
        }
        if (o.has("favorites")) {
            o.getAsJsonArray("favorites").forEach(e -> favorites.add(e.getAsString().toLowerCase(Locale.ROOT)));
        }
        if (o.has("history")) {
            for (JsonElement e : o.getAsJsonArray("history")) {
                Entry entry = readCacheEntry(e.getAsString());
                if (entry != null) {
                    history.add(entry);
                }
            }
        }
        if (o.has("active")) {
            pendingRestore = o.get("active").getAsString();
        }
    }
}
