package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.style;

/**
 * Seven wings. Each side is built in a local frame at the shoulder blade (+X outward, +Y up) and
 * mirrored; the frame flaps about the spine. Style speed sets the flap rate, scale the span.
 */
final class Wings {
    @FunctionalInterface
    private interface Side {
        void draw(Brush b, float flap, float t);
    }

    /** Scratch outline for {@link #veinedLobe}; cosmetics draw on the render thread only. */
    private static final float[] LOBE_X = new float[21];
    private static final float[] LOBE_Y = new float[21];

    private Wings() {
    }

    static void register(List<Cosmetic> out) {
        add(out, "wings_angel", "Angel", style(Material.GRADIENT, 0xFFFFFFFF, 0xFFE6E6FF, 0xFFFFE08A), 1f, Wings::angel);
        add(out, "wings_dragon", "Dragon", style(Material.METALLIC, 0xFF3A0B12, 0xFF120306, 0xFFFF5A3C), 0.7f, Wings::dragon);
        add(out, "wings_butterfly", "Butterfly", style(Material.GRADIENT, 0xFF4FA3FF, 0xFFFF7AD9, 0xFF111114), 1.6f, Wings::butterfly);
        add(out, "wings_mech", "Mechanical", style(Material.METALLIC, 0xFF8A8A93, 0xFF2A2A31, 0xFF4FE3FF), 0.6f, Wings::mechanical);
        add(out, "wings_energy", "Energy", style(Material.GLOW, 0xFF8B7CFF, 0xFF4FE3FF, 0xFFFFFFFF), 1.1f, Wings::energy);
        add(out, "wings_crystal", "Crystal", style(Material.GLASS, 0xFFBFEFFF, 0xFF5FB8FF, 0xFFFFFFFF), 0.8f, Wings::crystal);
        add(out, "wings_fairy", "Fairy", style(Material.GLASS, 0xFFF1ECFF, 0xFFC9B8FF, 0xFFFFFFFF), 1.3f, Wings::fairy);
    }

    private static void add(List<Cosmetic> out, String id, String name, dev.voidvisuals.cosmetic.Style def, float rate, Side side) {
        out.add(new Cosmetic(id, name, Slot.WINGS, Anchor.BODY, def, (b, p) -> pair(b, p, rate, side)));
    }

    private static void pair(Brush b, Pose p, float rate, Side side) {
        float t = p.time * b.style().speed;
        float moving = Math.min(1f, p.speed * 6f);
        float flap = (float) Math.sin(t * 3.2f * rate * (1f + moving)) * (0.25f + 0.2f * moving);
        for (int s = -1; s <= 1; s += 2) {
            b.push().translate(s * 0.07f, -0.2f, -0.17f);
            if (s < 0) {
                b.scale(-1f, 1f, 1f);
            }
            // Fold back about the spine, then flap.
            b.rotY(0.45f + flap).rotZ(0.12f + flap * 0.4f);
            side.draw(b, flap, t);
            b.pop();
        }
    }

    private static void angel(Brush b, float flap, float t) {
        for (int k = 0; k < 7; k++) {
            float ang = 0.55f - k * 0.2f;
            float len = 0.85f - k * 0.07f;
            float tx = (float) Math.cos(ang) * len;
            float ty = (float) Math.sin(ang) * len + 0.05f;
            b.push().translate(0f, -k * 0.015f, -k * 0.004f);
            b.blade(0f, 0f, tx, ty, 0.07f, 0.1f, 0.9f);
            b.pop();
        }
        b.blade(0f, 0.02f, 0.5f, 0.35f, 0.09f, 0.6f, 1f);
    }

    private static void dragon(Brush b, float flap, float t) {
        float[][] tips = {{0.95f, 0.45f}, {0.85f, 0.05f}, {0.65f, -0.3f}, {0.35f, -0.5f}};
        float elbowX = 0.45f;
        float elbowY = 0.4f;
        b.push();
        b.blade(0f, 0f, elbowX, elbowY, 0.04f, 0f, 0.3f);
        for (int i = 0; i < tips.length; i++) {
            b.blade(elbowX, elbowY, tips[i][0], tips[i][1], 0.018f, 0.3f, 0.5f);
        }
        float px = 0f;
        float py = -0.1f;
        for (int i = 0; i < tips.length; i++) {
            float sag = 0.05f * (float) Math.sin(t * 2f + i);
            b.tri(elbowX, elbowY, 0.002f, tips[i][0], tips[i][1], 0.002f, px, py + sag, 0.002f, 0.6f, 1f, 0.5f);
            px = tips[i][0];
            py = tips[i][1];
        }
        b.tri(elbowX, elbowY, 0.002f, px, py, 0.002f, 0f, -0.1f, 0.002f, 0.6f, 1f, 0.5f);
        b.pop();
    }

    private static void butterfly(Brush b, float flap, float t) {
        lobe(b, 0.05f, 0.05f, 0.5f, 0.42f, 0.32f, 0f);
        lobe(b, 0.03f, -0.06f, 0.32f, -0.34f, 0.22f, 0.5f);
    }

    /** A rounded wing lobe as a triangle fan from the root toward (cx, cy). */
    private static void lobe(Brush b, float rx, float ry, float cx, float cy, float r, float u) {
        int n = 14;
        for (int i = 0; i < n; i++) {
            float a0 = (float) (i * Math.PI * 2 / n);
            float a1 = (float) ((i + 1) * Math.PI * 2 / n);
            b.tri(rx, ry, 0f, cx + (float) Math.cos(a0) * r, cy + (float) Math.sin(a0) * r, 0f,
                    cx + (float) Math.cos(a1) * r, cy + (float) Math.sin(a1) * r, 0f, u, u + 0.5f, u + 0.5f);
        }
        b.glow(cx, cy, 0.01f, 0.12f, u + 0.5f, 0.45f);
    }

    private static void mechanical(Brush b, float flap, float t) {
        b.box(0.12f, 0.06f, 0f, 0.12f, 0.035f, 0.03f, 0f);
        b.push().translate(0.24f, 0.06f, 0f).rotZ(0.35f);
        b.box(0.16f, 0f, 0f, 0.16f, 0.03f, 0.025f, 0.3f);
        for (int k = 0; k < 5; k++) {
            float ang = -0.2f - k * 0.28f;
            b.push().translate(0.1f + k * 0.045f, 0f, 0.01f).rotZ(ang);
            b.box(0.2f - k * 0.015f, 0f, 0f, 0.2f - k * 0.015f, 0.018f, 0.008f, 0.5f + k * 0.1f);
            b.glow(0.4f - k * 0.03f, 0f, 0f, 0.04f, 1f, 0.8f);
            b.pop();
        }
        b.pop();
        b.glow(0.24f, 0.06f, 0.04f, 0.06f, 1f, 1f);
    }

    private static void energy(Brush b, float flap, float t) {
        for (int k = 0; k < 5; k++) {
            float ang = 0.6f - k * 0.3f;
            float len = 0.8f - k * 0.06f + 0.05f * (float) Math.sin(t * 4f + k);
            float tx = (float) Math.cos(ang) * len;
            float ty = (float) Math.sin(ang) * len;
            b.blade(0f, 0f, tx, ty, 0.05f, 0f, 1f);
            b.glow(tx, ty, 0f, 0.09f, 1f, 0.8f);
        }
    }

    private static void crystal(Brush b, float flap, float t) {
        for (int k = 0; k < 5; k++) {
            float ang = 0.5f - k * 0.26f;
            float len = 0.75f - k * 0.08f;
            float tx = (float) Math.cos(ang) * len;
            float ty = (float) Math.sin(ang) * len;
            float w = 0.07f;
            // Two blades crossed at 90 degrees make a faceted shard.
            b.blade(0f, 0f, tx, ty, w, 0.2f, 1f);
            b.push().rotX((float) Math.PI / 2f);
            b.blade(0f, 0f, tx, 0f, w * 0.6f, 0.2f, 1f);
            b.pop();
            if (((int) (t * 2f) + k) % 4 == 0) {
                b.glow(tx, ty, 0f, 0.06f, 1f, 0.9f);
            }
        }
    }

    /** Sheer veined wings: a tall upper wing and a smaller lower one, each with an edge and veins. */
    private static void fairy(Brush b, float flap, float t) {
        veinedLobe(b, 0.02f, 0.04f, 0.4f, 0.48f, 0.42f, 0.2f, 0.95f);
        veinedLobe(b, 0.02f, -0.04f, 0.3f, -0.3f, 0.24f, 0.14f, -0.5f);
    }

    /**
     * A see-through lobe: a fan from the root to an ellipse (half-axes ra along {@code rot}, rb
     * across), outlined, with veins from the root, all thin blades layered over the glass.
     */
    private static void veinedLobe(Brush b, float rx, float ry, float cx, float cy, float ra, float rb, float rot) {
        int n = 20;
        float cr = (float) Math.cos(rot);
        float sr = (float) Math.sin(rot);
        float[] ex = LOBE_X;
        float[] ey = LOBE_Y;
        for (int i = 0; i <= n; i++) {
            float a = (float) (i * Math.PI * 2 / n);
            float lx = (float) Math.cos(a) * ra;
            float ly = (float) Math.sin(a) * rb;
            ex[i] = cx + lx * cr - ly * sr;
            ey[i] = cy + lx * sr + ly * cr;
        }
        for (int i = 0; i < n; i++) {
            b.tri(rx, ry, 0f, ex[i], ey[i], 0f, ex[i + 1], ey[i + 1], 0f, 0f, 0.5f, 0.5f);
            b.blade(ex[i], ey[i], ex[i + 1], ey[i + 1], 0.012f, 1f, 1f);
        }
        for (int k = 0; k < n; k += 4) {
            b.blade(rx, ry, ex[k], ey[k], 0.007f, 1f, 1f);
        }
        b.glow(cx, cy, 0.01f, ra * 0.5f, 1f, 0.18f);
    }
}
