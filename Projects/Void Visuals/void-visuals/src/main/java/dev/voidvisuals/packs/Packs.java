package dev.voidvisuals.packs;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.JsonFiles;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackCompatibility;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackPosition;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.resource.ResourcePackProvider;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.resource.ResourceType;
import net.minecraft.resource.ZipResourcePack;
import net.minecraft.resource.featuretoggle.FeatureSet;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/**
 * Void Visuals packs: the built-in generated ones plus zips dropped into
 * config/voidvisuals/packs/. They are registered as normal resource packs (ids start with
 * "voidvisuals/"), so the game's own pack screen sees them too. Which are enabled lives in the
 * game's options like any pack; the order and per-pack settings live in packs.json.
 */
public final class Packs implements ResourcePackProvider {
    public static final String PREFIX = "voidvisuals/";
    private static final String ZIP_PREFIX = PREFIX + "zip/";
    private static final Packs INSTANCE = new Packs();
    private static final ResourcePackSource SOURCE = ResourcePackSource.create(
            t -> Text.translatable("pack.nameAndSource", t, Text.literal("Void Visuals")).formatted(Formatting.GRAY), true);

    /** One pack in the list. */
    public static final class Entry {
        public final String id;
        public final PackDef def;
        public final Path zip;
        public String name;
        public String description = "";
        public Identifier thumbnail;
        public int thumbW;
        public int thumbH;
        long stamp;
        /** pack.png bytes waiting to be uploaded on the render thread. */
        volatile byte[] thumbBytes;
        Identifier oldThumb;

        Entry(String id, PackDef def, Path zip) {
            this.id = id;
            this.def = def;
            this.zip = zip;
        }

        public boolean builtin() {
            return def != null;
        }
    }

    private final Path dir = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("packs");
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("packs.json");
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, PackSettings> settings = new HashMap<>();
    /** Our pack ids, highest priority first. */
    private final List<String> order = new ArrayList<>();
    private boolean loaded;
    private long dirtySince = -1L;
    private long applyAt = -1L;
    private boolean reloadNeeded;
    private long lastPoll;
    private String status = "";

    public static Packs get() {
        INSTANCE.ensureLoaded();
        return INSTANCE;
    }

    /** The provider handed to the game's pack manager (see MinecraftClientMixin). */
    public static ResourcePackProvider provider() {
        return INSTANCE;
    }

    public Path folder() {
        return dir;
    }

    public String status() {
        return status;
    }

    // ------------------------------------------------------------------ list

    /** All packs in display order: highest priority first. */
    public List<Entry> list() {
        ensureLoaded();
        List<Entry> out = new ArrayList<>();
        for (String id : order) {
            Entry e = entries.get(id);
            if (e != null) {
                out.add(e);
            }
        }
        return out;
    }

    public PackSettings settings(Entry e) {
        return settings.computeIfAbsent(e.id, id -> new PackSettings());
    }

    public boolean enabled(Entry e) {
        return MinecraftClient.getInstance().getResourcePackManager().getEnabledIds().contains(e.id);
    }

    public void setEnabled(Entry e, boolean on) {
        ResourcePackManager mgr = MinecraftClient.getInstance().getResourcePackManager();
        Set<String> ids = new LinkedHashSet<>(mgr.getEnabledIds());
        if (on) {
            ids.add(e.id);
        } else {
            ids.remove(e.id);
        }
        writeEnabled(ids);
        requestApply(false);
    }

    /** Moves a pack up (toward the top, higher priority) or down. */
    public void move(Entry e, int delta) {
        int i = order.indexOf(e.id);
        int j = i + delta;
        if (i < 0 || j < 0 || j >= order.size()) {
            return;
        }
        order.remove(i);
        order.add(j, e.id);
        markDirty();
        ResourcePackManager mgr = MinecraftClient.getInstance().getResourcePackManager();
        writeEnabled(new LinkedHashSet<>(mgr.getEnabledIds()));
        requestApply(false);
    }

    /** Called after a pack's settings change: regenerates its textures shortly after. */
    public void settingsChanged(Entry e) {
        markDirty();
        if (enabled(e)) {
            requestApply(true);
        }
    }

    // ------------------------------------------------------------------ applying

    /** Puts our enabled packs on top of the others, in our order. */
    private void writeEnabled(Set<String> enabled) {
        ResourcePackManager mgr = MinecraftClient.getInstance().getResourcePackManager();
        List<String> ids = new ArrayList<>();
        for (String id : enabled) {
            if (!id.startsWith(PREFIX)) {
                ids.add(id);
            }
        }
        for (int i = order.size() - 1; i >= 0; i--) {
            String id = order.get(i);
            if (enabled.contains(id) && mgr.hasProfile(id)) {
                ids.add(id);
            }
        }
        mgr.setEnabledProfiles(ids);
    }

    private void requestApply(boolean regenerate) {
        applyAt = System.currentTimeMillis() + 500L;
        reloadNeeded |= regenerate;
    }

    private void apply() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getOverlay() != null) {
            applyAt = System.currentTimeMillis() + 300L;
            return;
        }
        applyAt = -1L;
        RecolorPack.clearCache();
        List<String> before = new ArrayList<>(mc.options.resourcePacks);
        boolean force = reloadNeeded;
        reloadNeeded = false;
        // Saves the enabled list to options and reloads if it changed.
        mc.options.refreshResourcePacks(mc.getResourcePackManager());
        if (force && before.equals(mc.options.resourcePacks)) {
            mc.reloadResources();
        }
    }

    // ------------------------------------------------------------------ provider

    @Override
    public void register(Consumer<ResourcePackProfile> consumer) {
        ensureLoaded();
        scanFolder();
        for (Entry e : entries.values()) {
            ResourcePackProfile p = e.builtin() ? builtinProfile(e) : zipProfile(e);
            if (p != null) {
                consumer.accept(p);
            }
        }
    }

    private ResourcePackProfile builtinProfile(Entry e) {
        ResourcePackInfo info = new ResourcePackInfo(e.id, Text.literal(e.name), SOURCE, Optional.empty());
        ResourcePackProfile.PackFactory factory = new ResourcePackProfile.PackFactory() {
            @Override
            public ResourcePack open(ResourcePackInfo i) {
                PackSettings s = settings(e);
                Recipe r = switch (e.def.kind()) {
                    case THEME -> Recipes.theme(e.def.id(), e.def.theme(), s.pvpTweaks, s.blocks);
                    case WEAPONS -> Recipes.weapons(Map.copyOf(s.weaponColors), s.weaponStrength);
                    case SPEARMACE -> Recipes.spearMace();
                };
                LowerStack lower = LowerStack.below(i, e.id);
                return new RecolorPack(i, lower, true, true, Recipes.tinted(r, s.tint.copy(), false),
                        () -> PackIcons.icon(e.def), lower.key());
            }

            @Override
            public ResourcePack openWithOverlays(ResourcePackInfo i, ResourcePackProfile.Metadata m) {
                return open(i);
            }
        };
        ResourcePackProfile.Metadata meta = new ResourcePackProfile.Metadata(Text.literal(e.description),
                ResourcePackCompatibility.COMPATIBLE, FeatureSet.empty(), List.of());
        return new ResourcePackProfile(info, factory, meta,
                new ResourcePackPosition(false, ResourcePackProfile.InsertionPosition.TOP, false));
    }

    private ResourcePackProfile zipProfile(Entry e) {
        ResourcePackInfo info = new ResourcePackInfo(e.id, Text.literal(e.name), SOURCE, Optional.empty());
        ZipResourcePack.ZipBackedFactory zip = new ZipResourcePack.ZipBackedFactory(e.zip);
        ResourcePackProfile.PackFactory factory = new ResourcePackProfile.PackFactory() {
            @Override
            public ResourcePack open(ResourcePackInfo i) {
                return wrap(i, zip.open(i));
            }

            @Override
            public ResourcePack openWithOverlays(ResourcePackInfo i, ResourcePackProfile.Metadata m) {
                return wrap(i, zip.openWithOverlays(i, m));
            }

            private ResourcePack wrap(ResourcePackInfo i, ResourcePack base) {
                Grade tint = settings(e).tint;
                if (tint.isIdentity()) {
                    return base;
                }
                return new RecolorPack(i, base, true, false, Recipes.tinted(null, tint.copy(), true), null, "");
            }
        };
        try {
            return ResourcePackProfile.create(info, factory, ResourceType.CLIENT_RESOURCES,
                    new ResourcePackPosition(false, ResourcePackProfile.InsertionPosition.TOP, false));
        } catch (RuntimeException ex) {
            VoidVisuals.LOGGER.warn("Skipping pack {}: {}", e.zip.getFileName(), ex.toString());
            return null;
        }
    }

    // ------------------------------------------------------------------ folder

    private synchronized void scanFolder() {
        List<Path> zips;
        try {
            Files.createDirectories(dir);
            try (Stream<Path> s = Files.list(dir)) {
                zips = s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".zip") && Files.isRegularFile(p))
                        .sorted().toList();
            }
        } catch (IOException ex) {
            status = "Could not read the packs folder";
            return;
        }
        Set<String> seen = new LinkedHashSet<>();
        for (Path p : zips) {
            String id = ZIP_PREFIX + p.getFileName().toString();
            seen.add(id);
            long stamp = stamp(p);
            Entry old = entries.get(id);
            if (old != null && old.stamp == stamp) {
                continue;
            }
            Entry e = new Entry(id, null, p);
            e.stamp = stamp;
            readZipInfo(e, old);
            entries.put(id, e);
            if (!order.contains(id)) {
                order.add(0, id);
            }
        }
        entries.values().removeIf(e -> !e.builtin() && !seen.contains(e.id));
        int count = seen.size();
        status = count == 0 ? "No imported packs yet" : count + " imported";
    }

    private static long stamp(Path p) {
        try {
            return Files.getLastModifiedTime(p).toMillis() ^ Files.size(p) * 31L;
        } catch (IOException e) {
            return 0L;
        }
    }

    private void readZipInfo(Entry e, Entry old) {
        String file = e.zip.getFileName().toString();
        e.name = file.substring(0, file.length() - 4);
        try (ZipFile z = new ZipFile(e.zip.toFile())) {
            ZipEntry meta = z.getEntry("pack.mcmeta");
            if (meta != null) {
                try (InputStream in = z.getInputStream(meta)) {
                    JsonElement root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                    JsonObject pack = root.getAsJsonObject().getAsJsonObject("pack");
                    if (pack != null && pack.has("description")) {
                        e.description = plain(pack.get("description"));
                    }
                }
            }
            ZipEntry png = z.getEntry("pack.png");
            if (png != null) {
                byte[] bytes;
                try (InputStream in = z.getInputStream(png)) {
                    bytes = in.readAllBytes();
                }
                e.thumbBytes = bytes;
            }
            if (old != null) {
                e.oldThumb = old.thumbnail != null ? old.thumbnail : old.oldThumb;
            }
        } catch (Exception ex) {
            e.description = "Could not read this zip";
        }
    }

    /** The pack's thumbnail texture, uploading it on first use (render thread only). */
    public Identifier thumbnail(Entry e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (e.oldThumb != null) {
            mc.getTextureManager().destroyTexture(e.oldThumb);
            e.oldThumb = null;
        }
        byte[] bytes = e.thumbBytes;
        if (bytes != null) {
            e.thumbBytes = null;
            try {
                NativeImage img = NativeImage.read(bytes);
                Identifier id = Identifier.of(VoidVisuals.MOD_ID, "pack_thumb/" + Integer.toHexString(e.id.hashCode()) + "_" + Long.toHexString(e.stamp & 0xFFFFFFL));
                mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "vv pack thumb", img));
                e.thumbW = img.getWidth();
                e.thumbH = img.getHeight();
                e.thumbnail = id;
            } catch (Exception ex) {
                VoidVisuals.LOGGER.warn("Pack thumbnail failed for {}: {}", e.id, ex.toString());
                e.thumbnail = null;
            }
        }
        return e.thumbnail;
    }

    /** Text component JSON to plain text. */
    private static String plain(JsonElement el) {
        String s;
        if (el.isJsonPrimitive()) {
            s = el.getAsString();
        } else if (el.isJsonArray()) {
            StringBuilder b = new StringBuilder();
            for (JsonElement c : el.getAsJsonArray()) {
                b.append(plain(c));
            }
            s = b.toString();
        } else if (el.isJsonObject()) {
            JsonObject o = el.getAsJsonObject();
            StringBuilder b = new StringBuilder(o.has("text") ? o.get("text").getAsString() : "");
            if (o.has("extra")) {
                b.append(plain(o.get("extra")));
            }
            s = b.toString();
        } else {
            s = "";
        }
        return s.replaceAll("§.", "").replace('\n', ' ').trim();
    }

    public void openFolder() {
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
            // Opening will report the problem.
        }
        Util.getOperatingSystem().open(dir.toFile());
    }

    /** Rescans the folder now and reloads if an enabled pack changed. */
    public void rescan() {
        Map<String, Long> before = new HashMap<>();
        entries.values().forEach(e -> before.put(e.id, e.stamp));
        MinecraftClient mc = MinecraftClient.getInstance();
        ResourcePackManager mgr = mc.getResourcePackManager();
        Set<String> enabled = new LinkedHashSet<>(mgr.getEnabledIds());
        mgr.scanPacks();
        boolean changedEnabled = false;
        for (Entry e : entries.values()) {
            if (!e.builtin() && enabled.contains(e.id) && !Long.valueOf(e.stamp).equals(before.get(e.id))) {
                changedEnabled = true;
            }
        }
        for (String id : enabled) {
            if (id.startsWith(ZIP_PREFIX) && !entries.containsKey(id)) {
                changedEnabled = true;
            }
        }
        writeEnabled(enabled);
        if (changedEnabled) {
            requestApply(true);
        }
    }

    // ------------------------------------------------------------------ tick and persistence

    public void tick() {
        if (!loaded) {
            return;
        }
        long now = System.currentTimeMillis();
        if (applyAt >= 0 && now >= applyAt) {
            apply();
        }
        if (now - lastPoll > 2000L) {
            lastPoll = now;
            if (folderChanged()) {
                rescan();
            }
        }
        if (dirtySince >= 0 && now - dirtySince > 1000L) {
            save();
        }
    }

    private boolean folderChanged() {
        try (Stream<Path> s = Files.list(dir)) {
            List<Path> zips = s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".zip")).toList();
            int known = 0;
            for (Path p : zips) {
                Entry e = entries.get(ZIP_PREFIX + p.getFileName());
                if (e == null || e.stamp != stamp(p)) {
                    return true;
                }
                known++;
            }
            long zipsKnown = entries.values().stream().filter(e -> !e.builtin()).count();
            return known != zipsKnown;
        } catch (IOException e) {
            return false;
        }
    }

    public void markDirty() {
        if (dirtySince < 0) {
            dirtySince = System.currentTimeMillis();
        }
    }

    public void save() {
        dirtySince = -1L;
        JsonObject root = new JsonObject();
        JsonArray o = new JsonArray();
        order.removeIf(id -> !entries.containsKey(id));
        order.forEach(o::add);
        root.add("order", o);
        JsonObject all = new JsonObject();
        settings.forEach((id, s) -> all.add(id, s.toJson()));
        root.add("packs", all);
        JsonFiles.write(file, root);
    }

    private synchronized void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        for (PackDef d : BuiltinPacks.ALL) {
            Entry e = new Entry(d.packId(), d, null);
            e.name = d.name();
            e.description = d.description();
            entries.put(e.id, e);
        }
        JsonElement json = JsonFiles.read(file);
        if (json != null && json.isJsonObject()) {
            JsonObject root = json.getAsJsonObject();
            if (root.has("order") && root.get("order").isJsonArray()) {
                for (JsonElement el : root.getAsJsonArray("order")) {
                    String id = el.getAsString();
                    if (id.startsWith(PREFIX) && !order.contains(id)) {
                        order.add(id);
                    }
                }
            }
            if (root.has("packs") && root.get("packs").isJsonObject()) {
                root.getAsJsonObject("packs").entrySet().forEach(en -> {
                    if (en.getValue().isJsonObject()) {
                        settings.put(en.getKey(), PackSettings.fromJson(en.getValue().getAsJsonObject()));
                    }
                });
            }
        }
        for (PackDef d : BuiltinPacks.ALL) {
            if (!order.contains(d.packId())) {
                order.add(d.packId());
            }
        }
    }
}
