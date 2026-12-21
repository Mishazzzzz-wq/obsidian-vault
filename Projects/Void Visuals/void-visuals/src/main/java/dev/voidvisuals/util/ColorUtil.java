package dev.voidvisuals.util;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.UiSettings;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.ui.anim.UiClock;

/** ARGB color math. Colors are packed 0xAARRGGBB ints throughout the mod. */
public final class ColorUtil {
    public static final String MODE_THEME = "Theme";
    public static final String MODE_CUSTOM = "Custom";
    public static final String MODE_RAINBOW = "Rainbow";

    private ColorUtil() {
    }

    public static int alpha(int c) {
        return c >>> 24;
    }

    public static int red(int c) {
        return (c >> 16) & 0xFF;
    }

    public static int green(int c) {
        return (c >> 8) & 0xFF;
    }

    public static int blue(int c) {
        return c & 0xFF;
    }

    public static int argb(int a, int r, int g, int b) {
        return (clamp255(a) << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    public static int argbF(float a, float r, float g, float b) {
        return argb(Math.round(a * 255f), Math.round(r * 255f), Math.round(g * 255f), Math.round(b * 255f));
    }

    private static int clamp255(int v) {
        return v < 0 ? 0 : Math.min(255, v);
    }

    /** Multiplies the alpha channel by {@code factor} in [0, 1]. */
    public static int fade(int c, float factor) {
        int a = Math.round(alpha(c) * Math.max(0f, Math.min(1f, factor)));
        return (a << 24) | (c & 0x00FFFFFF);
    }

    public static int withAlpha(int c, int alpha) {
        return (clamp255(alpha) << 24) | (c & 0x00FFFFFF);
    }

    /** Linear blend of every channel, t in [0, 1]. */
    public static int lerp(int from, int to, float t) {
        float u = Math.max(0f, Math.min(1f, t));
        return argb(
                Math.round(alpha(from) + (alpha(to) - alpha(from)) * u),
                Math.round(red(from) + (red(to) - red(from)) * u),
                Math.round(green(from) + (green(to) - green(from)) * u),
                Math.round(blue(from) + (blue(to) - blue(from)) * u));
    }

    /** HSV (each in [0, 1]) to opaque RGB. */
    public static int hsvToRgb(float h, float s, float v) {
        float hh = (h - (float) Math.floor(h)) * 6f;
        int sector = (int) hh;
        float f = hh - sector;
        float p = v * (1f - s);
        float q = v * (1f - s * f);
        float t = v * (1f - s * (1f - f));
        float r;
        float g;
        float b;
        switch (sector) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return argbF(1f, r, g, b);
    }

    /** RGB to HSV; writes {h, s, v} into {@code out}. */
    public static void rgbToHsv(int c, float[] out) {
        float r = red(c) / 255f;
        float g = green(c) / 255f;
        float b = blue(c) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;
        float h;
        if (d == 0f) {
            h = 0f;
        } else if (max == r) {
            h = ((g - b) / d) % 6f;
        } else if (max == g) {
            h = (b - r) / d + 2f;
        } else {
            h = (r - g) / d + 4f;
        }
        h /= 6f;
        if (h < 0f) {
            h += 1f;
        }
        out[0] = h;
        out[1] = max == 0f ? 0f : d / max;
        out[2] = max;
    }

    /** A rainbow color cycling over time; {@code offset} shifts the hue (0..1). */
    public static int rainbow(float speed, float offset) {
        float hue = UiClock.nowSeconds() * 0.12f * speed + offset;
        return hsvToRgb(hue, 0.65f, 1f);
    }

    public static int themeAccent() {
        return VoidVisuals.config() != null ? VoidVisuals.config().ui().accentColor() : UiSettings.DEFAULT_ACCENT;
    }

    /**
     * Resolves a Theme | Custom | Rainbow color mode. The custom color's alpha is kept for every mode,
     * so a user-set transparency survives switching to Theme or Rainbow.
     */
    public static int resolve(ModeSetting mode, ColorSetting custom, float rainbowOffset) {
        int base = switch (mode.get()) {
            case MODE_THEME -> themeAccent();
            case MODE_RAINBOW -> rainbow(1f, rainbowOffset);
            default -> custom.resolved(rainbowOffset);
        };
        return withAlpha(base, alpha(custom.get()));
    }

    /** Relative luminance in [0, 1]; used to pick dark or light text on a colored surface. */
    public static float luminance(int c) {
        return (0.2126f * red(c) + 0.7152f * green(c) + 0.0722f * blue(c)) / 255f;
    }
}
