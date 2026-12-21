package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.CapeImages;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;
import dev.voidvisuals.cosmetic.Style;
import dev.voidvisuals.util.ColorUtil;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.fract;
import static dev.voidvisuals.cosmetic.content.Kit.rand;
import static dev.voidvisuals.cosmetic.content.Kit.style;

/**
 * Ten capes. All share one cloth mesh hanging from the shoulders that swings with movement and
 * ripples; each cape only supplies a color pattern over (u across, v down).
 */
final class Capes {
    @FunctionalInterface
    interface Pattern {
        int color(Style s, float u, float v, int col, int row, float t);
    }

    private static final int COLS = 8;
    private static final int ROWS = 12;

    private Capes() {
    }

    static void register(List<Cosmetic> out) {
        add(out, "cape_gradient", "Gradient", style(Material.GRADIENT, 0xFF8B7CFF, 0xFF2A1B6B, 0xFFFF7AD9), (s, u, v, c, r, t) -> {
            float k = fract(v * 0.8f - t * 0.15f);
            return k < 0.5f ? ColorUtil.lerp(s.primary, s.secondary, k * 2f) : ColorUtil.lerp(s.secondary, s.accent, (k - 0.5f) * 2f);
        });
        add(out, "cape_galaxy", "Galaxy", style(Material.GALAXY, 0xFF6B4CFF, 0xFF0B0620, 0xFFFFFFFF), (s, u, v, c, r, t) -> {
            float neb = 0.5f + 0.5f * (float) Math.sin(u * 5f + v * 4f + t * 0.4f);
            int base = ColorUtil.lerp(s.secondary, s.primary, neb * 0.55f);
            float star = rand(c * 131 + r * 17);
            if (star > 0.8f) {
                float tw = 0.5f + 0.5f * (float) Math.sin(t * 3f + star * 40f);
                base = ColorUtil.lerp(base, s.accent, tw);
            }
            return base;
        });
        add(out, "cape_flame", "Flame", style(Material.GRADIENT, 0xFFFF6A00, 0xFF3A0500, 0xFFFFE066), (s, u, v, c, r, t) -> {
            float lick = 0.45f + 0.3f * (float) Math.sin(u * 9f + t * 5f) * (float) Math.sin(u * 4f - t * 3f);
            int base = ColorUtil.lerp(s.secondary, s.primary, Math.min(1f, v * 1.2f));
            return v > lick ? ColorUtil.lerp(base, s.accent, Math.min(1f, (v - lick) * 2.5f)) : base;
        });
        add(out, "cape_waves", "Waves", style(Material.SOLID, 0xFF2FA8FF, 0xFF0B2A55, 0xFFBFEFFF), (s, u, v, c, r, t) -> {
            float w = 0.5f + 0.5f * (float) Math.sin(v * 14f + (float) Math.sin(u * 6f) * 1.5f - t * 2f);
            return w > 0.92f ? s.accent : ColorUtil.lerp(s.secondary, s.primary, w);
        });
        add(out, "cape_glitch", "Glitch", style(Material.SOLID, 0xFF1C1C22, 0xFF0E0E11, 0xFF4FFFB0), (s, u, v, c, r, t) -> {
            int tick = (int) (t * 8f);
            float g = rand(r * 977 + tick * 31 + (c / 3) * 7);
            if (g > 0.86f) {
                return (tick & 1) == 0 ? s.accent : 0xFFFF3D7F;
            }
            return ((r + tick / 4) % 4 == 0) ? ColorUtil.lerp(s.primary, s.accent, 0.15f) : s.primary;
        });
        add(out, "cape_checker", "Checker", style(Material.SOLID, 0xFFEDEDF0, 0xFF111114, 0xFF8B7CFF),
                (s, u, v, c, r, t) -> ((c + r) & 1) == 0 ? s.primary : s.secondary);
        add(out, "cape_logo", "Minimal Logo", style(Material.SOLID, 0xFF8B7CFF, 0xFF111114, 0xFFFFFFFF), (s, u, v, c, r, t) -> {
            float d = Math.abs(u - 0.5f) + Math.abs(v - 0.32f) * 0.8f;
            if (d < 0.07f) {
                return s.accent;
            }
            if (d < 0.17f) {
                return s.primary;
            }
            return v > 0.94f ? s.primary : s.secondary;
        });
        add(out, "cape_aurora", "Aurora", style(Material.GLOW, 0xFF4FFFB0, 0xFF061226, 0xFF8B7CFF), (s, u, v, c, r, t) -> {
            float curtain = 0.5f + 0.5f * (float) Math.sin(u * 7f + (float) Math.sin(v * 3f + t) * 2f + t * 0.6f);
            float fade = (1f - v) * curtain;
            int glow = ColorUtil.lerp(s.primary, s.accent, v);
            return ColorUtil.lerp(s.secondary, glow, fade);
        });
        add(out, "cape_split", "Split", style(Material.SOLID, 0xFFC0182B, 0xFF111114, 0xFFFFFFFF), (s, u, v, c, r, t) -> {
            float d = u + v * 0.7f - 0.85f;
            if (Math.abs(d) < 0.05f) {
                return s.accent;
            }
            return d > 0 ? s.primary : s.secondary;
        });
        out.add(new Cosmetic("cape_custom", "Custom Image", Slot.CAPES, Anchor.BODY,
                style(Material.SOLID, 0xFFFFFFFF, 0xFF2A2A31, 0xFFFFFFFF), (b, p) -> customCape(b, p)));
    }

    private static void add(List<Cosmetic> out, String id, String name, Style def, Pattern pattern) {
        out.add(new Cosmetic(id, name, Slot.CAPES, Anchor.BODY, def, (b, p) -> cloth(b, p, COLS, ROWS, pattern, null)));
    }

    private static void customCape(Brush b, Pose p) {
        // Custom cape images are files on your own computer, so other players' custom capes use the pattern.
        int[] grid = p.remote ? null : CapeImages.grid(b.style().variant);
        if (grid == null) {
            cloth(b, p, COLS, ROWS, (s, u, v, c, r, t) -> ((c + r) & 1) == 0 ? 0xFF2A2A31 : 0xFF1C1C22, null);
        } else {
            cloth(b, p, CapeImages.COLS, CapeImages.ROWS, null, grid);
        }
    }

    private static final float[] YS = new float[CapeImages.ROWS + 1];
    private static final float[] ZS = new float[CapeImages.ROWS + 1];

    /** Shared cloth mesh. Either a pattern or a sampled grid supplies the colors. */
    private static void cloth(Brush b, Pose p, int cols, int rows, Pattern pattern, int[] grid) {
        Style s = b.style();
        float t = p.time * s.speed;
        float width = 0.62f;
        float length = 0.98f;
        float swing = (float) Math.toRadians(p.capeSwing);
        // Build the hanging profile row by row: base swing plus a ripple that runs down the cloth.
        float y = -0.02f;
        float z = -0.145f;
        YS[0] = y;
        ZS[0] = z;
        float seg = length / rows;
        float ripple = 0.08f + Math.min(0.25f, p.speed * 1.2f);
        for (int r = 0; r < rows; r++) {
            float a = swing + (float) Math.sin(t * 3.2f - r * 0.55f) * ripple * (r / (float) rows);
            y -= (float) Math.cos(a) * seg;
            z -= (float) Math.sin(a) * seg;
            YS[r + 1] = y;
            ZS[r + 1] = z;
        }
        boolean add = s.material.additive();
        float alpha = s.opacity * (s.material == Material.GLASS ? 0.55f : 1f);
        for (int r = 0; r < rows; r++) {
            float shade = 1f - 0.25f * (r / (float) rows);
            for (int c = 0; c < cols; c++) {
                float u = (c + 0.5f) / cols;
                float v = (r + 0.5f) / rows;
                int color = grid != null ? grid[r * cols + c] : pattern.color(s, u, v, c, r, t);
                if (s.material == Material.RAINBOW) {
                    color = ColorUtil.hsvToRgb(fract(v * 0.6f + u * 0.2f + t * 0.2f), 0.75f, 1f);
                }
                int a = Math.round(ColorUtil.alpha(color) * alpha);
                if (a <= 2) {
                    continue;
                }
                int shaded = ColorUtil.withAlpha(ColorUtil.lerp(0xFF000000, color | 0xFF000000, shade), a);
                // Columns run from the wearer's right (-x) to left (+x) so images read correctly from behind.
                float x0 = width * 0.5f - c * width / cols;
                float x1 = width * 0.5f - (c + 1) * width / cols;
                b.rawQuad(x0, YS[r], ZS[r], x1, YS[r], ZS[r], x1, YS[r + 1], ZS[r + 1], x0, YS[r + 1], ZS[r + 1],
                        shaded, shaded, shaded, shaded, add);
                // Cloth is one sheet: draw the other side too, so it shows from every angle.
                b.rawQuad(x0, YS[r + 1], ZS[r + 1], x1, YS[r + 1], ZS[r + 1], x1, YS[r], ZS[r], x0, YS[r], ZS[r],
                        shaded, shaded, shaded, shaded, add);
            }
        }
    }
}
