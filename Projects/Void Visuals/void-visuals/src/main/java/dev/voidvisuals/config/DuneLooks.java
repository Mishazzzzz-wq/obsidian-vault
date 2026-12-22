package dev.voidvisuals.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.Map;

/**
 * Moves settings saved before the Dune looks to them. Every value is saved, so new defaults alone would only reach
 * new installs. A look the user changed in any way stays; saved configs and share codes are never touched.
 */
final class DuneLooks {
    /** Written to modules.json once done, so colors picked later are left alone. */
    static final String MARKER = "duneLooks";

    /** Settings that make up one look, with the defaults they had before. */
    private record Look(String module, Map<String, String> oldDefaults) {
    }

    private static final List<Look> LOOKS = List.of(
            new Look("Custom Sky", Map.of("Mode", "Aurora", "Zenith", "#FF1E3F8C", "Horizon", "#FF86B0E6", "Sunset", "#FFFF8A4C",
                    "Accent A", "#FF3CFFB0", "Accent B", "#FF8B5CFF", "Star Color", "#FFFFFFFF", "Cloud Color", "#00FFFFFF")),
            new Look("Atmosphere", Map.of("Fog Tint", "#FF9FB8D9")),
            new Look("Atmosphere", Map.of("Nether Fog Tint", "#FF5A1712")),
            new Look("Atmosphere", Map.of("End Fog Tint", "#FF1A1226")),
            new Look("Ambient Particles", Map.of("Color", "#CCFFE9B0")),
            new Look("Shader Skies", Map.of("Tint", "#FFB49CFF")),
            new Look("World Cubes", Map.of("Color", "#B3A8FFE0")),
            new Look("Shockwave", Map.of("Start Color", "#FFFFFFFF", "End Color", "#FF8B7CFF")));

    private DuneLooks() {
    }

    /** Drops untouched old looks from saved module settings, so the modules keep their new defaults. */
    static void upgrade(JsonObject modules) {
        if (modules.has(MARKER)) {
            return;
        }
        for (Look look : LOOKS) {
            if (modules.get(look.module()) instanceof JsonObject module && module.get("settings") instanceof JsonObject settings
                    && look.oldDefaults().entrySet().stream().allMatch(e -> isValue(settings.get(e.getKey()), e.getValue()))) {
                look.oldDefaults().keySet().forEach(settings::remove);
            }
        }
    }

    private static boolean isValue(JsonElement saved, String value) {
        return saved != null && saved.isJsonPrimitive() && saved.getAsString().equalsIgnoreCase(value);
    }
}
