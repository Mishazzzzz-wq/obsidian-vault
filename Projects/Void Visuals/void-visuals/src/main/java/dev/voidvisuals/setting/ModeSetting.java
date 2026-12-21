package dev.voidvisuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.List;

/** One choice out of a fixed list of named modes. */
public final class ModeSetting extends Setting<String> {
    private final List<String> modes;

    public ModeSetting(String name, String description, String defaultMode, List<String> modes) {
        super(name, description, modes.contains(defaultMode) ? defaultMode : modes.get(0));
        this.modes = List.copyOf(modes);
    }

    public List<String> modes() {
        return modes;
    }

    public int index() {
        return modes.indexOf(get());
    }

    public void cycle(int delta) {
        int i = Math.floorMod(index() + delta, modes.size());
        set(modes.get(i));
    }

    @Override
    public void set(String newValue) {
        if (modes.contains(newValue)) {
            super.set(newValue);
        }
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            set(json.getAsString());
        }
    }
}
