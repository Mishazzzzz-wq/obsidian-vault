package dev.voidvisuals.packs;

import com.google.gson.JsonObject;

/** Per-pack options: the tinter. */
public final class PackSettings {
    public final Grade tint = new Grade();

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
        } catch (RuntimeException ignored) {
            // A broken entry falls back to defaults.
        }
        return s;
    }
}
