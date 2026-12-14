package dev.voidvisuals.packs;

import com.google.gson.JsonObject;

/**
 * A color transform for textures: optional gradient map (dark → mid → light by luminance), hue
 * shift, saturation (Vibrant goes up to 5x), contrast, and Pale (desaturate plus white lift).
 */
public final class Grade {
    public float saturation = 1f;
    public float hue;
    public float contrast = 1f;
    public float brightness = 1f;
    public float pale;
    public float mapMix;
    public int map0 = 0xFF000000;
    public int map1 = 0xFF808080;
    public int map2 = 0xFFFFFFFF;

    public Grade copy() {
        Grade g = new Grade();
        g.set(this);
        return g;
    }

    public void set(Grade o) {
        saturation = o.saturation;
        hue = o.hue;
        contrast = o.contrast;
        brightness = o.brightness;
        pale = o.pale;
        mapMix = o.mapMix;
        map0 = o.map0;
        map1 = o.map1;
        map2 = o.map2;
    }

    public boolean isIdentity() {
        return saturation == 1f && hue == 0f && contrast == 1f && brightness == 1f && pale == 0f && mapMix == 0f;
    }

    public Grade map(int dark, int mid, int light, float mix) {
        map0 = dark;
        map1 = mid;
        map2 = light;
        mapMix = mix;
        return this;
    }

    public int apply(int argb) {
        float r = ((argb >> 16) & 0xFF) / 255f;
        float g = ((argb >> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        if (mapMix > 0f) {
            float lum = 0.299f * r + 0.587f * g + 0.114f * b;
            int m = lum < 0.5f ? lerpRgb(map0, map1, lum * 2f) : lerpRgb(map1, map2, (lum - 0.5f) * 2f);
            r += (((m >> 16) & 0xFF) / 255f - r) * mapMix;
            g += (((m >> 8) & 0xFF) / 255f - g) * mapMix;
            b += ((m & 0xFF) / 255f - b) * mapMix;
        }
        if (hue != 0f || saturation != 1f) {
            float max = Math.max(r, Math.max(g, b));
            float min = Math.min(r, Math.min(g, b));
            float v = max;
            float d = max - min;
            float s = max <= 0f ? 0f : d / max;
            float h;
            if (d <= 1e-6f) {
                h = 0f;
            } else if (max == r) {
                h = ((g - b) / d) % 6f;
            } else if (max == g) {
                h = (b - r) / d + 2f;
            } else {
                h = (r - g) / d + 4f;
            }
            h = h * 60f + hue;
            h = ((h % 360f) + 360f) % 360f;
            s = Math.min(1f, s * saturation);
            float c = v * s;
            float x = c * (1f - Math.abs((h / 60f) % 2f - 1f));
            float mm = v - c;
            float rr, gg, bb;
            int sector = (int) (h / 60f);
            switch (sector) {
                case 0 -> { rr = c; gg = x; bb = 0; }
                case 1 -> { rr = x; gg = c; bb = 0; }
                case 2 -> { rr = 0; gg = c; bb = x; }
                case 3 -> { rr = 0; gg = x; bb = c; }
                case 4 -> { rr = x; gg = 0; bb = c; }
                default -> { rr = c; gg = 0; bb = x; }
            }
            r = rr + mm;
            g = gg + mm;
            b = bb + mm;
        }
        if (contrast != 1f || brightness != 1f) {
            r = (r - 0.5f) * contrast + 0.5f;
            g = (g - 0.5f) * contrast + 0.5f;
            b = (b - 0.5f) * contrast + 0.5f;
            r *= brightness;
            g *= brightness;
            b *= brightness;
        }
        if (pale > 0f) {
            float lum = 0.299f * r + 0.587f * g + 0.114f * b;
            r += (lum - r) * pale;
            g += (lum - g) * pale;
            b += (lum - b) * pale;
            float lift = pale * 0.45f;
            r += (1f - r) * lift;
            g += (1f - g) * lift;
            b += (1f - b) * lift;
        }
        return (argb & 0xFF000000) | to8(r) << 16 | to8(g) << 8 | to8(b);
    }

    private static int to8(float v) {
        return Math.max(0, Math.min(255, Math.round(v * 255f)));
    }

    public static int lerpRgb(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** A short key for caches: changes whenever the transform changes. */
    public String key() {
        return saturation + "/" + hue + "/" + contrast + "/" + brightness + "/" + pale + "/" + mapMix + "/" + map0 + "/" + map1 + "/" + map2;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("saturation", saturation);
        o.addProperty("hue", hue);
        o.addProperty("pale", pale);
        return o;
    }

    /** Reads only the tinter fields (saturation, hue, pale). */
    public static Grade tintFromJson(JsonObject o) {
        Grade g = new Grade();
        if (o == null) {
            return g;
        }
        if (o.has("saturation")) g.saturation = Math.max(0f, Math.min(5f, o.get("saturation").getAsFloat()));
        if (o.has("hue")) g.hue = Math.max(-180f, Math.min(180f, o.get("hue").getAsFloat()));
        if (o.has("pale")) g.pale = Math.max(0f, Math.min(1f, o.get("pale").getAsFloat()));
        return g;
    }
}
