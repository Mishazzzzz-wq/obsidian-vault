package dev.voidvisuals.cosmetic;

import dev.voidvisuals.character.mesh.Surface;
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

    /**
     * Color of a sculpted mesh: each {@link Surface} catches the light its own way (polished steel and
     * gold, soft cloth, dull leather). Any material but Solid paints over that with its own effect.
     * {@code shade} darkens creases and gaps.
     */
    public int surface(Surface kind, int color, float u, float nx, float ny, float nz, float y, float shade, int face) {
        Style s = style;
        if (s.material != Material.SOLID) {
            int was = s.primary;
            s.primary = color;
            int c = scale(color(u, nx, ny, nz, y, face), shade);
            s.primary = was;
            return c;
        }
        // A key light from the upper front left, a weaker one from behind, and the sky.
        float key = Math.max(0f, nx * 0.42f + ny * 0.62f + nz * 0.66f);
        float back = Math.max(0f, nx * -0.45f + ny * 0.35f + nz * -0.82f);
        float sky = 0.5f + 0.5f * ny;
        float light;
        float shine = 0f;
        int shineColor = 0xFFFFFFFF;
        switch (kind) {
            case STEEL -> {
                // Polished plate: a dark horizon band between the lit top and the floor's reflection.
                float band = 1f - 0.36f * bump(ny, -0.42f, 0.20f);
                light = (0.27f + 0.50f * key + 0.30f * back + 0.22f * sky) * band;
                shine = 0.60f * power(nx * 0.30f + ny * 0.42f + nz * 0.86f, 26) + 0.11f * power(nx * 0.35f + ny * 0.62f + nz * 0.70f, 5)
                        + 0.42f * power(nx * -0.66f + ny * 0.30f + nz * 0.69f, 30) + 0.40f * power(nx * -0.35f + ny * 0.45f + nz * -0.82f, 18);
                shineColor = 0xFFEAF0F6;
            }
            case GOLD -> {
                float band = 1f - 0.42f * bump(ny, -0.18f, 0.25f);
                light = (0.42f + 0.52f * key + 0.32f * back + 0.20f * sky) * band;
                shine = 0.85f * power(nx * 0.22f + ny * 0.60f + nz * 0.77f, 16) + 0.35f * power(nx * -0.55f + ny * -0.15f + nz * 0.82f, 18)
                        + 0.4f * power(nx * -0.35f + ny * 0.45f + nz * -0.82f, 16);
                shineColor = 0xFFFFE9A0;
            }
            case LEATHER -> {
                light = 0.50f + 0.45f * key + 0.22f * back + 0.10f * sky;
                shine = 0.16f * power(nx * 0.30f + ny * 0.52f + nz * 0.80f, 8);
                shineColor = 0xFFFFD9B8;
            }
            case EYE -> {
                light = 0.55f + 0.2f * key;
                shine = 0.30f * power(nx * 0.25f + ny * 0.45f + nz * 0.86f, 40);
            }
            case LINING -> light = 0.40f + 0.22f * key + 0.16f * back + 0.10f * sky;
            case DARK -> light = 0.6f + 0.3f * key;
            default -> light = 0.46f + 0.44f * key + 0.30f * back + 0.16f * sky;
        }
        int c = scale(color, light * shade);
        if (shine > 0.004f) {
            c = ColorUtil.lerp(c, shineColor, Math.min(1f, shine * shade * shade));
        }
        return ColorUtil.withAlpha(c, Math.round(255f * clamp01(s.opacity * (ColorUtil.alpha(color) / 255f))));
    }

    /** A smooth bump of height 1 around {@code at}. */
    private static float bump(float v, float at, float width) {
        float d = (v - at) / width;
        return 1f / (1f + d * d);
    }

    private static float power(float dot, int n) {
        if (dot <= 0.5f) {
            return 0f;
        }
        // Repeated squaring: Math.pow is slow, and this runs several times per vertex.
        float base = Math.min(1f, dot);
        float out = 1f;
        for (; n > 0; n >>= 1) {
            if ((n & 1) != 0) {
                out *= base;
            }
            base *= base;
        }
        return out;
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
