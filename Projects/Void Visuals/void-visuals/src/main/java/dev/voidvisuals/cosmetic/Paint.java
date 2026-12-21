package dev.voidvisuals.cosmetic;

import dev.voidvisuals.util.ColorUtil;

/**
 * Turns a {@link Style} into per-vertex colors. Inputs per vertex: {@code u} (a 0..1 coordinate
 * along the shape, used by gradients and rainbows), the face normal (for fake lighting and
 * metallic highlights), its height (for hologram scanlines) and a face id (for galaxy stars).
 */
public final class Paint {
    private static final float LX = 0.33f;
    private static final float LY = 0.88f;
    private static final float LZ = 0.35f;

    private Style style;
    private float time;

    public void begin(Style style, float time) {
        this.style = style;
        this.time = time;
    }

    public Style style() {
        return style;
    }

    public float time() {
        return time;
    }

    public boolean additive() {
        return style.material.additive();
    }

    /** Base (unlit) color at u, before material effects. */
    public int base(float u) {
        Style s = style;
        return switch (s.material) {
            case GRADIENT -> u < 0.5f ? ColorUtil.lerp(s.primary, s.secondary, u * 2f)
                    : ColorUtil.lerp(s.secondary, s.accent, (u - 0.5f) * 2f);
            case RAINBOW -> ColorUtil.hsvToRgb(fract(u * 0.8f + time * 0.25f * s.speed), 0.75f, 1f) | 0xFF000000;
            case GALAXY -> ColorUtil.lerp(s.secondary, s.primary, 0.25f + 0.25f * (float) Math.sin(u * 6f + time * s.speed));
            default -> s.primary;
        };
    }

    public int color(float u, float nx, float ny, float nz, float y, int face) {
        Style s = style;
        float dot = Math.max(0f, nx * LX + ny * LY + nz * LZ);
        float shade = 0.58f + 0.42f * Math.max(dot, Math.abs(nx * LX + ny * LY + nz * LZ) * 0.6f);
        int c = base(u);
        float alpha = s.opacity;
        switch (s.material) {
            case METALLIC -> {
                c = scale(c, 0.45f + 0.75f * shade);
                float spec = (float) Math.pow(Math.max(0f, ny * 0.7f + nx * 0.5f + nz * 0.5f), 10.0);
                spec += 0.25f * (float) Math.pow(0.5f + 0.5f * Math.sin(y * 9f + time * 1.5f * s.speed), 18.0);
                c = ColorUtil.lerp(c, s.accent | 0xFF000000, Math.min(1f, spec));
            }
            case GLASS -> {
                float rim = 1f - Math.abs(ny);
                c = ColorUtil.lerp(c, 0xFFFFFFFF, 0.15f + 0.35f * rim * rim);
                alpha *= 0.42f + 0.25f * rim;
            }
            case GLOW -> c = ColorUtil.lerp(c, 0xFFFFFFFF, 0.15f);
            case GALAXY -> {
                c = scale(c, shade);
                int h = hash(face * 31 + (int) (u * 23f));
                float twinkle = 0.5f + 0.5f * (float) Math.sin(time * 3f * s.speed + (h & 255));
                if ((h & 7) == 0) {
                    c = ColorUtil.lerp(c, s.accent | 0xFF000000, 0.35f + 0.65f * twinkle);
                }
            }
            case HOLOGRAPHIC -> {
                float scan = 0.55f + 0.45f * (float) Math.sin(y * 60f - time * 6f * s.speed);
                float shimmer = 0.5f + 0.5f * (float) Math.sin(u * 9f + time * 2.2f * s.speed);
                c = ColorUtil.lerp(s.primary, s.secondary, shimmer);
                alpha *= 0.35f + 0.5f * scan;
            }
            case OUTLINE -> {
            }
            default -> c = scale(c, shade);
        }
        return ColorUtil.withAlpha(c, Math.round(255f * clamp01(alpha * (ColorUtil.alpha(c) / 255f))));
    }

    /** Color of glow sprites (halos, auras, sparkles). */
    public int glowColor(float u, float strength) {
        int c = style.material == Material.HOLOGRAPHIC ? style.primary : base(u);
        return ColorUtil.withAlpha(c, Math.round(255f * clamp01(strength * style.glow * style.opacity)));
    }

    private static int scale(int c, float f) {
        return ColorUtil.argb(ColorUtil.alpha(c), Math.min(255, Math.round(ColorUtil.red(c) * f)),
                Math.min(255, Math.round(ColorUtil.green(c) * f)), Math.min(255, Math.round(ColorUtil.blue(c) * f)));
    }

    private static float fract(float v) {
        return v - (float) Math.floor(v);
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(1f, v);
    }

    private static int hash(int x) {
        x ^= x >>> 16;
        x *= 0x7feb352d;
        x ^= x >>> 15;
        x *= 0x846ca68b;
        x ^= x >>> 16;
        return x;
    }
}
