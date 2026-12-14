package dev.voidvisuals.packs;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;

/** Per-pack options: the tinter, plus the theme and weapon-color options of built-in packs. */
public final class PackSettings {
    public static final String[] WEAPONS = {"sword", "axe", "mace", "spear", "totem", "shield", "crystal"};

    public final Grade tint = new Grade();
    /** Theme packs: short swords, small totem, clean hit particles and a glass hotbar. */
    public boolean pvpTweaks = true;
    /** Theme packs: recolor blocks too (off by default; it is heavier to generate). */
    public boolean blocks;
    public final Map<String, Integer> weaponColors = new LinkedHashMap<>();
    public float weaponStrength = 0.85f;

    public PackSettings() {
        weaponColors.put("sword", 0xFF4FE3FF);
        weaponColors.put("axe", 0xFFFF5C8A);
        weaponColors.put("mace", 0xFFB06CFF);
        weaponColors.put("spear", 0xFF59FFA0);
        weaponColors.put("totem", 0xFFFFD84F);
        weaponColors.put("shield", 0xFF6FA8FF);
        weaponColors.put("crystal", 0xFFFF7AE0);
    }

    /** Vibrant mode: saturation up to 5x. Pale mode: desaturate and lift toward white. */
    public void vibrant(float amount) {
        tint.saturation = 1f + 4f * amount;
        tint.pale = 0f;
    }

    public void pale(float amount) {
        tint.saturation = 1f - 0.8f * amount;
        tint.pale = 0.6f * amount;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.add("tint", tint.toJson());
        o.addProperty("pvpTweaks", pvpTweaks);
        o.addProperty("blocks", blocks);
        JsonObject w = new JsonObject();
        weaponColors.forEach((k, v) -> w.addProperty(k, String.format("#%08X", v)));
        o.add("weaponColors", w);
        o.addProperty("weaponStrength", weaponStrength);
        return o;
    }

    public static PackSettings fromJson(JsonObject o) {
        PackSettings s = new PackSettings();
        if (o == null) {
            return s;
        }
        try {
            if (o.has("tint") && o.get("tint").isJsonObject()) {
                s.tint.set(Grade.tintFromJson(o.getAsJsonObject("tint")));
            }
            if (o.has("pvpTweaks")) s.pvpTweaks = o.get("pvpTweaks").getAsBoolean();
            if (o.has("blocks")) s.blocks = o.get("blocks").getAsBoolean();
            if (o.has("weaponStrength")) s.weaponStrength = Math.max(0f, Math.min(1f, o.get("weaponStrength").getAsFloat()));
            if (o.has("weaponColors") && o.get("weaponColors").isJsonObject()) {
                o.getAsJsonObject("weaponColors").entrySet().forEach(e -> {
                    if (s.weaponColors.containsKey(e.getKey())) {
                        try {
                            String hex = e.getValue().getAsString().replace("#", "");
                            int c = (int) Long.parseLong(hex, 16);
                            s.weaponColors.put(e.getKey(), hex.length() <= 6 ? 0xFF000000 | c : c);
                        } catch (RuntimeException ignored) {
                            // Keep the default color.
                        }
                    }
                });
            }
        } catch (RuntimeException ignored) {
            // A broken entry falls back to defaults.
        }
        return s;
    }
}
