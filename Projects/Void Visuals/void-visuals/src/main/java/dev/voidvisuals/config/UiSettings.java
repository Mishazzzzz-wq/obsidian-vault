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
    /** Dune sand. */
    public static final int DEFAULT_ACCENT = 0xFFE8BE5A;
    public static final int DEFAULT_ACCENT_END = 0xFFF6E0A4;
    /** The default before the client was renamed to Dune Client. */
    private static final int OLD_DEFAULT_ACCENT = 0xFF8B7CFF;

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
    public final dev.voidvisuals.setting.ModeSetting menuStyle = new dev.voidvisuals.setting.ModeSetting("Menu Style",
            "Classic: this menu. Panels: floating category panels with check marks and gradient themes",
            "Classic", List.of("Classic", "Panels"));

    // Performance.
    public final dev.voidvisuals.setting.BooleanSetting potato = new dev.voidvisuals.setting.BooleanSetting("Potato Mode",
            "Lowest quality for every effect; the look stays as close as possible", false);
    public final dev.voidvisuals.setting.ModeSetting postQuality = new dev.voidvisuals.setting.ModeSetting("Post Effects Quality",
            "Blur and bloom resolution (sky glow, fog blur, Vibrant bloom)", "High", List.of("Low", "Medium", "High"));
    public final NumberSetting particleDensity = new NumberSetting("Particle Density",
            "Share of ambient and glow particles that are drawn", 1.0, 0.25, 1.0, 0.05).suffix("x");
    public final dev.voidvisuals.setting.BooleanSetting debugOverlay = new dev.voidvisuals.setting.BooleanSetting("Debug Overlay",
            "Frame time per module and render system (top left)", false);

    /** Sidebar section the menu last showed; reopened next time. Not shown on the Settings page. */
    public String lastSection = "HOME";
    /** Second color of a gradient theme (0 = derived from the accent). Set from the Panels theme grid. */
    public int accentEnd;
    /** Colors saved from any color picker (newest first). */
    public final java.util.List<Integer> swatches = new java.util.ArrayList<>();

    private final List<Setting<?>> all = List.of(accent, blurStrength, animationSpeed, guiScale, menuKey, menuStyle,
            potato, postQuality, particleDensity, debugOverlay);

    public UiSettings() {
        animationSpeed.setOwnerListener(this::apply);
        debugOverlay.setOwnerListener(this::apply);
    }

    /** 0 = Low, 1 = Medium, 2 = High; Potato Mode forces Low. */
    public int postQualityLevel() {
        return potato.get() ? 0 : postQuality.index();
    }

    /** Particle share, 0.25 to 1; Potato Mode caps it at 0.35. */
    public float particleShare() {
        float d = particleDensity.get().floatValue();
        return potato.get() ? Math.min(d, 0.35f) : d;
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
        dev.voidvisuals.perf.Perf.on = debugOverlay.get();
    }

    public void resetToDefaults() {
        accent.set(DEFAULT_ACCENT);
        blurStrength.set(0.6);
        animationSpeed.set(1.0);
        guiScale.set(0.0);
        menuKey.set(GLFW.GLFW_KEY_RIGHT_SHIFT);
        menuStyle.set("Classic");
        accentEnd = 0;
        potato.set(false);
        postQuality.set("High");
        particleDensity.set(1.0);
        debugOverlay.set(false);
        apply();
    }

    JsonObject toJson() {
        JsonObject obj = new JsonObject();
        for (Setting<?> s : all) {
            obj.add(s.name(), s.toJson());
        }
        obj.addProperty("lastSection", lastSection);
        obj.addProperty("accentEnd", accentEnd);
        obj.addProperty("duneTheme", true);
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
        if (obj.has("accentEnd") && obj.get("accentEnd").isJsonPrimitive()) {
            accentEnd = obj.get("accentEnd").getAsInt();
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
        // Saved before the Dune theme: move the old default accent over, but keep a color the user picked.
        if (!obj.has("duneTheme") && accent.get() == OLD_DEFAULT_ACCENT && accentEnd == 0) {
            accent.set(DEFAULT_ACCENT);
        }
        apply();
    }
}
