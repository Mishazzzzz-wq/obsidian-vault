package dev.voidvisuals.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.anim.UiClock;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Global UI preferences shown on the Settings page. Persisted to config/voidvisuals/settings.json. */
public final class UiSettings {
    public static final int DEFAULT_ACCENT = 0xFF8B7CFF;

    public final ColorSetting accent = new ColorSetting("Accent Color",
            "Used by every \"Theme\" color mode", DEFAULT_ACCENT);
    public final NumberSetting blurStrength = new NumberSetting("Blur Strength",
            "How much the world behind the menu blurs", 0.6, 0.0, 1.0, 0.05);
    public final NumberSetting animationSpeed = new NumberSetting("Animation Speed",
            "Multiplier for every UI animation", 1.0, 0.25, 3.0, 0.05).suffix("x");
    public final NumberSetting guiScale = new NumberSetting("GUI Scale",
            "Size of this menu; Auto follows Minecraft's GUI scale", 0.0, 0.0, 4.0, 0.5).zeroLabel("Auto");
    public final KeybindSetting menuKey = new KeybindSetting("Menu Key",
            "Opens this menu", GLFW.GLFW_KEY_RIGHT_SHIFT);

    /** Sidebar section the menu last showed; reopened next time. Not shown on the Settings page. */
    public String lastSection = "HOME";
    /** Colors saved from any color picker (newest first). */
    public final java.util.List<Integer> swatches = new java.util.ArrayList<>();

    private final List<Setting<?>> all = List.of(accent, blurStrength, animationSpeed, guiScale, menuKey);

    public UiSettings() {
        animationSpeed.setOwnerListener(this::apply);
    }

    public List<Setting<?>> all() {
        return all;
    }

    public int accentColor() {
        return accent.get();
    }

    /** Pushes values that live outside this object (animation clock) after load or edit. */
    public void apply() {
        UiClock.setSpeed(animationSpeed.get().floatValue());
    }

    public void resetToDefaults() {
        accent.set(DEFAULT_ACCENT);
        blurStrength.set(0.6);
        animationSpeed.set(1.0);
        guiScale.set(0.0);
        menuKey.set(GLFW.GLFW_KEY_RIGHT_SHIFT);
        apply();
    }

    JsonObject toJson() {
        JsonObject obj = new JsonObject();
        for (Setting<?> s : all) {
            obj.add(s.name(), s.toJson());
        }
        obj.addProperty("lastSection", lastSection);
        com.google.gson.JsonArray sw = new com.google.gson.JsonArray();
        swatches.forEach(sw::add);
        obj.add("swatches", sw);
        return obj;
    }

    void fromJson(JsonElement json) {
        if (json == null || !json.isJsonObject()) {
            return;
        }
        JsonObject obj = json.getAsJsonObject();
        if (obj.has("lastSection") && obj.get("lastSection").isJsonPrimitive()) {
            lastSection = obj.get("lastSection").getAsString();
        }
        if (obj.has("swatches") && obj.get("swatches").isJsonArray()) {
            swatches.clear();
            for (JsonElement e : obj.getAsJsonArray("swatches")) {
                if (e.isJsonPrimitive()) {
                    swatches.add(e.getAsInt());
                }
            }
        }
        for (Setting<?> s : all) {
            if (obj.has(s.name())) {
                s.fromJson(obj.get(s.name()));
            }
        }
        apply();
    }
}
