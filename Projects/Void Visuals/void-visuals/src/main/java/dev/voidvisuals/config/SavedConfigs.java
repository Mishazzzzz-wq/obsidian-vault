package dev.voidvisuals.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.setting.KeybindSetting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Named snapshots of every module's state ("configs"), each with an optional load keybind.
 * Persisted to config/voidvisuals/configs.json.
 */
public final class SavedConfigs {
    /** One saved setup. {@code modules} uses the same layout as modules.json. */
    public static final class Entry {
        private String name;
        private int key;
        private final JsonObject modules;

        Entry(String name, int key, JsonObject modules) {
            this.name = name;
            this.key = key;
            this.modules = modules;
        }

        public String name() {
            return name;
        }

        public int key() {
            return key;
        }

        public void setKey(int key) {
            this.key = key;
        }

        public JsonObject modules() {
            return modules;
        }

        void rename(String newName) {
            this.name = newName;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public List<Entry> entries() {
        return Collections.unmodifiableList(entries);
    }

    /** Saves a snapshot under {@code name}, replacing an existing config with the same name. */
    public Entry put(String name, JsonObject modules) {
        for (Entry e : entries) {
            if (e.name().equalsIgnoreCase(name)) {
                e.rename(name);
                Entry replaced = new Entry(name, e.key(), modules);
                entries.set(entries.indexOf(e), replaced);
                return replaced;
            }
        }
        Entry created = new Entry(name, KeybindSetting.UNBOUND, modules);
        entries.add(created);
        return created;
    }

    public void remove(Entry entry) {
        entries.remove(entry);
    }

    /** A name not yet used, based on {@code base}: "Imported", "Imported 2", ... */
    public String uniqueName(String base) {
        String candidate = base;
        int n = 2;
        while (contains(candidate)) {
            candidate = base + " " + n++;
        }
        return candidate;
    }

    public boolean contains(String name) {
        for (Entry e : entries) {
            if (e.name().equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    /** The share payload for one config: {"name": ..., "modules": {...}}. */
    public static JsonObject sharePayload(Entry entry) {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", entry.name());
        obj.add("modules", entry.modules().deepCopy());
        return obj;
    }

    JsonArray toJson() {
        JsonArray array = new JsonArray();
        for (Entry e : entries) {
            JsonObject obj = new JsonObject();
            obj.addProperty("name", e.name());
            obj.addProperty("key", e.key());
            obj.add("modules", e.modules());
            array.add(obj);
        }
        return array;
    }

    void fromJson(JsonElement json) {
        entries.clear();
        if (json == null || !json.isJsonArray()) {
            return;
        }
        for (JsonElement el : json.getAsJsonArray()) {
            if (!el.isJsonObject()) {
                continue;
            }
            JsonObject obj = el.getAsJsonObject();
            if (!obj.has("name") || !obj.has("modules") || !obj.get("modules").isJsonObject()) {
                continue;
            }
            String name = obj.get("name").getAsString();
            int key = obj.has("key") && obj.get("key").isJsonPrimitive() ? obj.get("key").getAsInt() : KeybindSetting.UNBOUND;
            entries.add(new Entry(name, key, obj.getAsJsonObject("modules")));
        }
    }
}
