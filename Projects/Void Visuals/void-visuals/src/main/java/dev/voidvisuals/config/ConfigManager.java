package dev.voidvisuals.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.ModuleManager;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;

/**
 * Owns the three config files under config/voidvisuals/:
 * modules.json (module state), settings.json (UI settings), configs.json (saved configs).
 * Changes call {@link #markDirty()}; the tick handler writes at most once per second.
 */
public final class ConfigManager {
    private static final long SAVE_DELAY_MS = 1000L;

    private final Path directory = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals");
    private final Path modulesFile = directory.resolve("modules.json");
    private final Path settingsFile = directory.resolve("settings.json");
    private final Path configsFile = directory.resolve("configs.json");

    private final UiSettings uiSettings = new UiSettings();
    private final SavedConfigs savedConfigs = new SavedConfigs();
    private long dirtySince = -1L;
    private Runnable saveListener = () -> { };

    /** Called after every autosave (the menu shows a "Config saved" toast). */
    public void onSaved(Runnable listener) {
        this.saveListener = listener == null ? () -> { } : listener;
    }

    public UiSettings ui() {
        return uiSettings;
    }

    public SavedConfigs saved() {
        return savedConfigs;
    }

    public void loadAll(ModuleManager modules) {
        JsonElement modulesJson = JsonFiles.read(modulesFile);
        if (modulesJson != null && modulesJson.isJsonObject()) {
            DuneLooks.upgrade(modulesJson.getAsJsonObject());
            applyModules(modules, modulesJson.getAsJsonObject());
        }
        uiSettings.fromJson(JsonFiles.read(settingsFile));
        uiSettings.apply();
        savedConfigs.fromJson(JsonFiles.read(configsFile));
    }

    /** Schedules an autosave. Cheap; safe to call on every edit. */
    public void markDirty() {
        if (dirtySince < 0) {
            dirtySince = System.currentTimeMillis();
        }
    }

    /** Called every client tick: flushes pending changes once the debounce delay has passed. */
    public void tick(ModuleManager modules) {
        if (dirtySince >= 0 && System.currentTimeMillis() - dirtySince >= SAVE_DELAY_MS) {
            saveNow(modules);
        }
    }

    public void saveNow(ModuleManager modules) {
        dirtySince = -1L;
        JsonObject snapshot = snapshotModules(modules);
        snapshot.addProperty(DuneLooks.MARKER, true);
        JsonFiles.write(modulesFile, snapshot);
        JsonFiles.write(settingsFile, uiSettings.toJson());
        JsonFiles.write(configsFile, savedConfigs.toJson());
        saveListener.run();
    }

    /** Serializes every module's enabled flag and settings. */
    public static JsonObject snapshotModules(ModuleManager manager) {
        JsonObject root = new JsonObject();
        for (Module module : manager.all()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("enabled", module.isSwitchedOn());
            JsonObject values = new JsonObject();
            for (Setting<?> setting : module.settings()) {
                if (!setting.isTransient()) {
                    values.add(setting.name(), setting.toJson());
                }
            }
            obj.add("settings", values);
            root.add(module.name(), obj);
        }
        return root;
    }

    /**
     * Applies a snapshot. Settings are written before the enabled flag so onEnable sees final values.
     * Modules missing from the snapshot are left untouched.
     */
    public static void applyModules(ModuleManager manager, JsonObject root) {
        root = migrate(root);
        for (Module module : manager.all()) {
            JsonElement entry = root.get(module.name());
            if (entry == null || !entry.isJsonObject()) {
                continue;
            }
            JsonObject obj = entry.getAsJsonObject();
            if (obj.has("settings") && obj.get("settings").isJsonObject()) {
                JsonObject values = obj.getAsJsonObject("settings");
                for (Setting<?> setting : module.settings()) {
                    if (!setting.isTransient() && values.has(setting.name())) {
                        setting.fromJson(values.get(setting.name()));
                    }
                }
            }
            if (obj.has("enabled") && obj.get("enabled").isJsonPrimitive()) {
                module.setEnabled(obj.get("enabled").getAsBoolean());
            }
            module.onSettingsLoaded();
        }
    }

    private static JsonObject migrate(JsonObject root) {
        return migrateOverlay(migrateFreecam(root));
    }

    /**
     * Older saves had the parts of PvP Overlay as modules of their own. The overlay is on if any of them was, so
     * everything looks as before. If none was, they get their default switches: turning the overlay on would do
     * nothing otherwise. Returns a copy if anything changes.
     */
    private static JsonObject migrateOverlay(JsonObject root) {
        Module overlay = Modules.PVP_OVERLAY;
        if (root.has(overlay.name()) || overlay.parts().stream().noneMatch(part -> root.has(part.name()))) {
            return root;
        }
        JsonObject copy = root.deepCopy();
        boolean any = overlay.parts().stream().anyMatch(part -> root.get(part.name()) instanceof JsonObject o
                && o.get("enabled") instanceof JsonPrimitive on && on.getAsBoolean());
        if (!any) {
            for (Module part : overlay.parts()) {
                if (copy.get(part.name()) instanceof JsonObject o) {
                    o.addProperty("enabled", part.defaultEnabled());
                }
            }
        }
        JsonObject entry = new JsonObject();
        entry.addProperty("enabled", any);
        copy.add(overlay.name(), entry);
        return copy;
    }

    /**
     * Older saves had two freecams: "Freecam" (stopped at blocks) and "Noclip Freecam". The regular one
     * was removed and Noclip Freecam took the name, so a saved "Noclip Freecam" entry now belongs to
     * "Freecam" and replaces the old regular freecam's settings. Returns a copy; the input is unchanged.
     */
    private static JsonObject migrateFreecam(JsonObject root) {
        if (!root.has("Noclip Freecam")) {
            return root;
        }
        JsonObject copy = root.deepCopy();
        copy.add("Freecam", copy.remove("Noclip Freecam"));
        return copy;
    }
}
