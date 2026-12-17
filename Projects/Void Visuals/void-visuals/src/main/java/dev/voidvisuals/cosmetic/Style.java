package dev.voidvisuals.cosmetic;

import com.google.gson.JsonObject;

/** Per-cosmetic look: material, three colors, opacity, glow, scale, offset and animation speed. */
public final class Style {
    public Material material = Material.SOLID;
    public int primary = 0xFF8B7CFF;
    public int secondary = 0xFF3A2F8F;
    public int accent = 0xFFFFFFFF;
    public float opacity = 1f;
    public float glow = 0.35f;
    public float scale = 1f;
    public float offsetX;
    public float offsetY;
    public float offsetZ;
    public float speed = 1f;
    /** Free index for cosmetics with variants (e.g. which custom cape image). */
    public int variant;

    public Style copy() {
        Style s = new Style();
        s.set(this);
        return s;
    }

    public void set(Style o) {
        material = o.material;
        primary = o.primary;
        secondary = o.secondary;
        accent = o.accent;
        opacity = o.opacity;
        glow = o.glow;
        scale = o.scale;
        offsetX = o.offsetX;
        offsetY = o.offsetY;
        offsetZ = o.offsetZ;
        speed = o.speed;
        variant = o.variant;
    }

    public Style colors(Material m, int p, int s, int a) {
        material = m;
        primary = p;
        secondary = s;
        accent = a;
        return this;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("material", material.name());
        o.addProperty("primary", primary);
        o.addProperty("secondary", secondary);
        o.addProperty("accent", accent);
        o.addProperty("opacity", opacity);
        o.addProperty("glow", glow);
        o.addProperty("scale", scale);
        o.addProperty("offsetX", offsetX);
        o.addProperty("offsetY", offsetY);
        o.addProperty("offsetZ", offsetZ);
        o.addProperty("speed", speed);
        o.addProperty("variant", variant);
        return o;
    }

    public static Style fromJson(JsonObject o, Style fallback) {
        Style s = fallback.copy();
        try {
            if (o.has("material")) {
                s.material = Material.valueOf(o.get("material").getAsString());
            }
            if (o.has("primary")) s.primary = o.get("primary").getAsInt();
            if (o.has("secondary")) s.secondary = o.get("secondary").getAsInt();
            if (o.has("accent")) s.accent = o.get("accent").getAsInt();
            if (o.has("opacity")) s.opacity = clamp(o.get("opacity").getAsFloat(), 0.05f, 1f);
            if (o.has("glow")) s.glow = clamp(o.get("glow").getAsFloat(), 0f, 1f);
            if (o.has("scale")) s.scale = clamp(o.get("scale").getAsFloat(), 0.3f, 3f);
            if (o.has("offsetX")) s.offsetX = clamp(o.get("offsetX").getAsFloat(), -1f, 1f);
            if (o.has("offsetY")) s.offsetY = clamp(o.get("offsetY").getAsFloat(), -1f, 1f);
            if (o.has("offsetZ")) s.offsetZ = clamp(o.get("offsetZ").getAsFloat(), -1f, 1f);
            if (o.has("speed")) s.speed = clamp(o.get("speed").getAsFloat(), 0f, 4f);
            if (o.has("variant")) s.variant = Math.max(0, o.get("variant").getAsInt());
        } catch (RuntimeException ignored) {
            // Keep whatever parsed; bad values fall back to defaults.
        }
        return s;
    }

    private static float clamp(float v, float lo, float hi) {
        // NaN (possible in a look from the cosmetics server) becomes the low end.
        return v >= lo ? Math.min(hi, v) : lo;
    }
}
