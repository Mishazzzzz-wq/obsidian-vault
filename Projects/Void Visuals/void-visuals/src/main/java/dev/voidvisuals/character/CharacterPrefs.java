package dev.voidvisuals.character;

import com.google.gson.JsonObject;
import dev.voidvisuals.cosmetic.Style;
import java.util.HashMap;
import java.util.Map;

/**
 * Per-character settings. The {@link Style} carries scale, colors, material and glow (built-in
 * characters are painted with it; imported ones use its primary color as a tint). Bone overrides only apply to imported models.
 */
public final class CharacterPrefs {
    public final Style style;
    public boolean keepArmor = true;
    /** First-person arm: 0 = the character's arm, 1 = the vanilla arm, 2 = hidden. */
    public int firstPerson;
    /** Imported models only: how strongly the primary color tints the texture (0 = untouched). */
    public float tintStrength;
    public final Map<String, Part> boneOverrides = new HashMap<>();

    public CharacterPrefs(Style style) {
        this.style = style;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.add("style", style.toJson());
        o.addProperty("keepArmor", keepArmor);
        o.addProperty("firstPerson", firstPerson);
        o.addProperty("tintStrength", tintStrength);
        JsonObject bones = new JsonObject();
        boneOverrides.forEach((k, v) -> bones.addProperty(k, v.name()));
        o.add("bones", bones);
        return o;
    }

    public static CharacterPrefs fromJson(JsonObject o, Style fallback) {
        CharacterPrefs p = new CharacterPrefs(o.has("style") && o.get("style").isJsonObject()
                ? Style.fromJson(o.getAsJsonObject("style"), fallback) : fallback.copy());
        if (o.has("keepArmor")) {
            p.keepArmor = o.get("keepArmor").getAsBoolean();
        }
        if (o.has("firstPerson")) {
            p.firstPerson = Math.max(0, Math.min(2, o.get("firstPerson").getAsInt()));
        }
        if (o.has("tintStrength")) {
            p.tintStrength = Math.max(0f, Math.min(1f, o.get("tintStrength").getAsFloat()));
        }
        if (o.has("bones") && o.get("bones").isJsonObject()) {
            o.getAsJsonObject("bones").entrySet().forEach(e -> {
                Part part = Part.byName(e.getValue().getAsString());
                if (part != null) {
                    p.boneOverrides.put(e.getKey(), part);
                }
            });
        }
        return p;
    }
}
