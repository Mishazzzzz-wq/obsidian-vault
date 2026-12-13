package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.style;

/** Four masks and bandanas. The face is the +Z side of the head (z = 0.25), eyes at about y 0.3. */
final class Masks {
    private Masks() {
    }

    static void register(List<Cosmetic> out) {
        out.add(new Cosmetic("mask_bandana", "Bandana", Slot.MASKS, Anchor.HEAD,
                style(Material.SOLID, 0xFFC0182B, 0xFF6A0A16, 0xFFFFFFFF), Masks::bandana));
        out.add(new Cosmetic("mask_ninja", "Ninja Wrap", Slot.MASKS, Anchor.HEAD,
                style(Material.SOLID, 0xFF1C1C22, 0xFF0E0E11, 0xFF8B7CFF), Masks::ninja));
        out.add(new Cosmetic("mask_visor", "Cyber Visor", Slot.MASKS, Anchor.HEAD,
                style(Material.HOLOGRAPHIC, 0xFF4FE3FF, 0xFFFF4FD8, 0xFFFFFFFF), Masks::visor));
        out.add(new Cosmetic("mask_fox", "Fox Mask", Slot.MASKS, Anchor.HEAD,
                style(Material.GRADIENT, 0xFFF3F0EA, 0xFFC0182B, 0xFF111114), Masks::fox));
    }

    private static void bandana(Brush b, Pose p) {
        float e = 0.262f;
        b.quad(-e, 0.2f, e, e, 0.2f, e, e, 0.0f, e, -e, 0.0f, e, 0f, 0f, 0.6f, 0.6f);
        b.quad(e, 0.2f, e, e, 0.2f, -e, e, 0.0f, -e, e, 0.0f, e, 0f, 0f, 0.6f, 0.6f);
        b.quad(-e, 0.2f, -e, -e, 0.2f, e, -e, 0.0f, e, -e, 0.0f, -e, 0f, 0f, 0.6f, 0.6f);
        b.quad(-e, 0.2f, -e, e, 0.2f, -e, e, 0.0f, -e, -e, 0.0f, -e, 0f, 0f, 0.6f, 0.6f);
        // Knot tails flutter at the back.
        float sway = (float) Math.sin(p.time * 4f * b.style().speed) * 0.05f + Math.min(0.2f, p.speed);
        b.tri(-0.05f, 0.15f, -e, 0.05f, 0.15f, -e, 0.06f, -0.08f, -e - 0.08f - sway, 0.5f, 0.5f, 1f);
        b.tri(-0.05f, 0.15f, -e, 0.05f, 0.15f, -e, -0.09f, -0.06f, -e - 0.06f - sway, 0.5f, 0.5f, 1f);
    }

    private static void ninja(Brush b, Pose p) {
        float e = 0.264f;
        b.quad(-e, 0.28f, e, e, 0.28f, e, e, 0.2f, e, -e, 0.2f, e, 0f, 0f, 0f, 0f);
        b.box(0f, 0.24f, 0f, e, 0.04f, e, 0f);
        float sway = (float) Math.sin(p.time * 3.5f * b.style().speed) * 0.06f + Math.min(0.25f, p.speed * 1.5f);
        for (int s = -1; s <= 1; s += 2) {
            b.push().translate(s * 0.04f, 0.24f, -e);
            b.quad(-0.03f, 0.02f, 0f, 0.03f, 0.02f, 0f, 0.03f + s * 0.03f, -0.3f, -0.12f - sway, -0.03f + s * 0.03f, -0.3f, -0.12f - sway, 0f, 0f, 1f, 1f);
            b.pop();
        }
    }

    private static void visor(Brush b, Pose p) {
        // A curved band wrapping the eye line.
        int n = 10;
        float r = 0.3f;
        for (int i = 0; i < n; i++) {
            float a0 = (float) (Math.PI * (0.15 + 0.7 * i / n));
            float a1 = (float) (Math.PI * (0.15 + 0.7 * (i + 1) / n));
            float x0 = (float) Math.cos(a0) * r;
            float z0 = (float) Math.sin(a0) * r;
            float x1 = (float) Math.cos(a1) * r;
            float z1 = (float) Math.sin(a1) * r;
            b.quad(x0, 0.36f, z0, x1, 0.36f, z1, x1, 0.25f, z1, x0, 0.25f, z0, i / (float) n, (i + 1) / (float) n, (i + 1) / (float) n, i / (float) n);
        }
        float scan = (float) Math.sin(p.time * 3f * b.style().speed);
        b.glow(scan * 0.18f, 0.305f, 0.3f, 0.05f, 0.5f, 0.9f);
    }

    private static void fox(Brush b, Pose p) {
        float z = 0.27f;
        b.quad(-0.24f, 0.45f, z, 0.24f, 0.45f, z, 0.24f, 0.12f, z, -0.24f, 0.12f, z, 0f, 0f, 0f, 0f);
        // Snout.
        b.tri(-0.1f, 0.22f, z, 0.1f, 0.22f, z, 0f, 0.14f, z + 0.12f, 0f, 0f, 0f);
        b.tri(-0.1f, 0.22f, z, 0f, 0.14f, z + 0.12f, 0f, 0.1f, z, 0f, 0f, 0f);
        b.tri(0.1f, 0.22f, z, 0f, 0.1f, z, 0f, 0.14f, z + 0.12f, 0f, 0f, 0f);
        // Ears and cheek marks in the secondary color (gradient end).
        for (int s = -1; s <= 1; s += 2) {
            b.tri(s * 0.24f, 0.45f, z, s * 0.08f, 0.45f, z, s * 0.2f, 0.62f, z - 0.03f, 0f, 0f, 0f);
            b.tri(s * 0.2f, 0.47f, z + 0.002f, s * 0.11f, 0.47f, z + 0.002f, s * 0.18f, 0.57f, z - 0.02f, 0.5f, 0.5f, 0.5f);
            b.quad(s * 0.22f, 0.25f, z + 0.002f, s * 0.12f, 0.27f, z + 0.002f, s * 0.12f, 0.25f, z + 0.002f, s * 0.22f, 0.23f, z + 0.002f, 0.5f, 0.5f, 0.5f, 0.5f);
        }
        // Eye slits stay dark.
        b.push().translate(0f, 0f, 0.003f);
        for (int s = -1; s <= 1; s += 2) {
            b.quad(s * 0.15f, 0.33f, z, s * 0.05f, 0.31f, z, s * 0.05f, 0.29f, z, s * 0.15f, 0.31f, z, 1f, 1f, 1f, 1f);
        }
        b.pop();
    }
}
