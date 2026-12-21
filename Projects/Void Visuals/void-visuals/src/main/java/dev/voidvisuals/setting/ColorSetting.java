package dev.voidvisuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.voidvisuals.util.ColorUtil;

/**
 * An ARGB color stored as an int, plus an optional "chroma" flag that cycles the hue over time
 * while keeping the stored alpha. Serialized as "#AARRGGBB", or {"color": "#AARRGGBB", "chroma": true}
 * when chroma is on.
 */
public final class ColorSetting extends Setting<Integer> {
    private boolean chroma;

    public ColorSetting(String name, String description, int defaultArgb) {
        super(name, description, defaultArgb);
    }

    public boolean chroma() {
        return chroma;
    }

    public void setChroma(boolean value) {
        if (chroma != value) {
            chroma = value;
            notifyChanged();
        }
    }

    /** The color to render with: the stored color, or a rainbow with the stored alpha in chroma mode. */
    public int resolved() {
        return resolved(0f);
    }

    /** Like {@link #resolved()}, with a hue offset so neighbouring elements can be staggered. */
    public int resolved(float hueOffset) {
        if (!chroma) {
            return get();
        }
        return ColorUtil.withAlpha(ColorUtil.rainbow(1f, hueOffset), ColorUtil.alpha(get()));
    }

    public float red() {
        return ((get() >> 16) & 0xFF) / 255f;
    }

    public float green() {
        return ((get() >> 8) & 0xFF) / 255f;
    }

    public float blue() {
        return (get() & 0xFF) / 255f;
    }

    public float alpha() {
        return ((get() >>> 24) & 0xFF) / 255f;
    }

    @Override
    public void reset() {
        setChroma(false);
        super.reset();
    }

    public static String toHex(int argb) {
        return String.format("#%08X", argb);
    }

    /** Parses "#RRGGBB" or "#AARRGGBB" (the "#" is optional). Returns null when invalid. */
    public static Integer parseHex(String input) {
        String s = input.trim();
        if (s.startsWith("#")) {
            s = s.substring(1);
        }
        if (s.length() == 6) {
            s = "FF" + s;
        }
        if (s.length() != 8) {
            return null;
        }
        try {
            return (int) Long.parseLong(s, 16);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public JsonElement toJson() {
        if (!chroma) {
            return new JsonPrimitive(toHex(get()));
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("color", toHex(get()));
        obj.addProperty("chroma", true);
        return obj;
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json == null) {
            return;
        }
        String hex = null;
        boolean chromaValue = false;
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            hex = json.getAsString();
        } else if (json.isJsonObject()) {
            JsonObject obj = json.getAsJsonObject();
            if (obj.has("color") && obj.get("color").isJsonPrimitive()) {
                hex = obj.get("color").getAsString();
            }
            chromaValue = obj.has("chroma") && obj.get("chroma").isJsonPrimitive() && obj.get("chroma").getAsBoolean();
        }
        Integer parsed = hex == null ? null : parseHex(hex);
        if (parsed != null) {
            set(parsed);
            setChroma(chromaValue);
        }
    }
}
