package dev.voidvisuals.character;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.character.content.BuiltinCharacters;
import dev.voidvisuals.config.JsonFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;

/**
 * The character list (built in plus imported from config/voidvisuals/characters/), which one is
 * active, and per-character settings. Saved to config/voidvisuals/characters.json.
 */
public final class Characters {
    private static final Characters INSTANCE = new Characters();

    private final Path dir = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("characters");
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("characters.json");
    private final Map<String, CharacterModel> byId = new LinkedHashMap<>();
    private final List<CharacterModel> builtins = new ArrayList<>();
    private List<CharacterModel> imported = List.of();
    private final Map<String, CharacterPrefs> prefs = new HashMap<>();
    /** Saved prefs for imported characters that are not loaded (yet). */
    private final Map<String, JsonObject> pendingPrefs = new HashMap<>();
    private String activeId;
    private boolean loaded;
    private boolean scanning;
    private long dirtySince = -1L;
    private String status = "";

    public static Characters get() {
        INSTANCE.ensureLoaded();
        return INSTANCE;
    }

    public Path folder() {
        return dir;
    }

    public List<CharacterModel> all() {
        List<CharacterModel> out = new ArrayList<>(builtins);
        out.addAll(imported);
        return out;
    }

    public List<CharacterModel> builtins() {
        return Collections.unmodifiableList(builtins);
    }

    public List<CharacterModel> imported() {
        return imported;
    }

    public CharacterModel byId(String id) {
        return id == null ? null : byId.get(id);
    }

    /** The character you are wearing, or null for your normal skin. */
    public CharacterModel active() {
        return byId(activeId);
    }

    public void setActive(CharacterModel c) {
        activeId = c == null ? null : c.id();
        markDirty();
    }

    public CharacterPrefs prefs(CharacterModel c) {
        return prefs.computeIfAbsent(c.id(), id -> {
            JsonObject saved = pendingPrefs.remove(id);
            return saved != null ? CharacterPrefs.fromJson(saved, c.defaults()) : new CharacterPrefs(c.defaults().copy());
        });
    }

    public void resetPrefs(CharacterModel c) {
        prefs.put(c.id(), new CharacterPrefs(c.defaults().copy()));
        markDirty();
    }

    public boolean scanning() {
        return scanning;
    }

    /** A short line about the last folder scan, for the page header. */
    public String status() {
        return status;
    }

    /** Re-reads the characters folder in the background; the list updates when it finishes. */
    public void rescan() {
        if (scanning) {
            return;
        }
        scanning = true;
        CompletableFuture.supplyAsync(this::loadFolder, Util.getIoWorkerExecutor())
                .whenComplete((list, err) -> MinecraftClient.getInstance().execute(() -> {
                    scanning = false;
                    if (err != null) {
                        status = "Could not read the folder";
                        VoidVisuals.LOGGER.warn("Character scan failed", err);
                        return;
                    }
                    for (CharacterModel old : imported) {
                        byId.remove(old.id());
                    }
                    imported = list;
                    for (CharacterModel c : list) {
                        byId.put(c.id(), c);
                    }
                    status = list.isEmpty() ? "No imported models yet" : list.size() + " imported";
                }));
    }

    private List<CharacterModel> loadFolder() {
        List<CharacterModel> out = new ArrayList<>();
        try {
            Files.createDirectories(dir);
            List<Path> files;
            try (Stream<Path> s = Files.list(dir)) {
                files = s.filter(ModelImporter::isModelFile).sorted().toList();
            }
            for (Path p : files) {
                ImportedCharacter c = ModelImporter.load(p);
                if (c != null) {
                    out.add(c);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return out;
    }

    public void openFolder() {
        try {
            Files.createDirectories(dir);
        } catch (IOException ignored) {
            // Opening will report the problem.
        }
        Util.getOperatingSystem().open(dir.toFile());
    }

    // ------------------------------------------------------------------ persistence

    public void markDirty() {
        if (dirtySince < 0) {
            dirtySince = System.currentTimeMillis();
        }
    }

    public void tick() {
        if (dirtySince >= 0 && System.currentTimeMillis() - dirtySince > 1000L) {
            save();
        }
    }

    public void save() {
        dirtySince = -1L;
        JsonObject root = new JsonObject();
        if (activeId != null) {
            root.addProperty("active", activeId);
        }
        JsonObject all = new JsonObject();
        pendingPrefs.forEach(all::add);
        prefs.forEach((id, p) -> all.add(id, p.toJson()));
        root.add("characters", all);
        JsonFiles.write(file, root);
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        BuiltinCharacters.register(builtins);
        for (CharacterModel c : builtins) {
            byId.put(c.id(), c);
        }
        JsonElement json = JsonFiles.read(file);
        if (json != null && json.isJsonObject()) {
            JsonObject root = json.getAsJsonObject();
            if (root.has("active")) {
                activeId = root.get("active").getAsString();
            }
            if (root.has("characters") && root.get("characters").isJsonObject()) {
                root.getAsJsonObject("characters").entrySet().forEach(e -> {
                    if (e.getValue().isJsonObject()) {
                        pendingPrefs.put(e.getKey(), e.getValue().getAsJsonObject());
                    }
                });
            }
        }
        rescan();
    }
}
