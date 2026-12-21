package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.style;

/** Five halos floating above the head. */
final class Halos {
    private Halos() {
    }

    static void register(List<Cosmetic> out) {
        out.add(new Cosmetic("halo_classic", "Classic Halo", Slot.HALOS, Anchor.HEAD,
                style(Material.GLOW, 0xFFFFE08A, 0xFFFFB347, 0xFFFFFFFF), Halos::classic));
        out.add(new Cosmetic("halo_double", "Double Halo", Slot.HALOS, Anchor.HEAD,
                style(Material.GLOW, 0xFF8B7CFF, 0xFF4FE3FF, 0xFFFFFFFF), Halos::doubleHalo));
        out.add(new Cosmetic("halo_spiked", "Spiked Halo", Slot.HALOS, Anchor.HEAD,
                style(Material.METALLIC, 0xFFDADAE0, 0xFF5C5C66, 0xFFFFFFFF), Halos::spiked));
        out.add(new Cosmetic("halo_glitch", "Glitch Halo", Slot.HALOS, Anchor.HEAD,
                style(Material.HOLOGRAPHIC, 0xFF4FFFB0, 0xFFFF3D7F, 0xFFFFFFFF), Halos::glitch));
        out.add(new Cosmetic("halo_light_crown", "Light Crown", Slot.HALOS, Anchor.HEAD,
                style(Material.GLOW, 0xFF6BFFF0, 0xFF1FC8D8, 0xFFFFFFFF), Halos::crown));
    }

    private static float bob(Brush b, Pose p) {
        return (float) Math.sin(p.time * 2f * b.style().speed) * 0.025f;
    }

    private static void classic(Brush b, Pose p) {
        float y = 0.72f + bob(b, p);
        b.band(0f, y, 0f, 0.28f, 0.06f, 0.02f, 40);
        for (int i = 0; i < 12; i++) {
            float a = (float) (i / 12.0 * Math.PI * 2 + p.time * 0.8f * b.style().speed);
            b.glow((float) Math.cos(a) * 0.28f, y + 0.01f, (float) Math.sin(a) * 0.28f, 0.09f, i / 12f, 0.55f);
        }
    }

    private static void doubleHalo(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        float y = 0.72f + bob(b, p);
        b.push().translate(0f, y, 0f).rotY(t).rotX(0.25f);
        b.band(0f, 0f, 0f, 0.3f, 0.04f, 0.015f, 40);
        b.pop();
        b.push().translate(0f, y + 0.05f, 0f).rotY(-t * 1.3f).rotZ(0.3f);
        b.band(0f, 0f, 0f, 0.22f, 0.03f, 0.015f, 36);
        b.pop();
        b.glow(0f, y + 0.02f, 0f, 0.25f, 0.5f, 0.35f);
    }

    private static void spiked(Brush b, Pose p) {
        float y = 0.7f + bob(b, p);
        b.push().translate(0f, y, 0f).rotY(p.time * 0.5f * b.style().speed);
        b.band(0f, 0f, 0f, 0.27f, 0.035f, 0.025f, 32);
        for (int i = 0; i < 12; i++) {
            float a = (float) (i * Math.PI / 6);
            b.push().rotY(-a).translate(0.29f, 0.012f, 0f).rotZ(-(float) Math.PI / 2f);
            b.cone(0f, 0f, 0f, 0.02f, 0.09f, 5, 0.2f, 1f);
            b.pop();
        }
        b.pop();
    }

    private static void glitch(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        int tick = (int) (t * 10f);
        float y = 0.72f + bob(b, p);
        for (int i = 0; i < 16; i++) {
            if (Kit.rand(i * 31 + tick) < 0.2f) {
                continue;
            }
            float a0 = (float) (i * Math.PI / 8);
            float a1 = (float) ((i + 0.8f) * Math.PI / 8);
            float jitter = Kit.rand(i * 7 + tick * 3) < 0.15f ? 0.03f : 0f;
            float r = 0.28f + jitter;
            b.quad((float) Math.cos(a0) * (r - 0.03f), y, (float) Math.sin(a0) * (r - 0.03f),
                    (float) Math.cos(a0) * (r + 0.03f), y, (float) Math.sin(a0) * (r + 0.03f),
                    (float) Math.cos(a1) * (r + 0.03f), y, (float) Math.sin(a1) * (r + 0.03f),
                    (float) Math.cos(a1) * (r - 0.03f), y, (float) Math.sin(a1) * (r - 0.03f), i / 16f, i / 16f, i / 16f, i / 16f);
        }
    }

    /** A glowing ring with tall and short light spikes standing on it, like a crown made of light. */
    private static void crown(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        float y = 0.76f + bob(b, p);
        float r = 0.34f;
        b.push().translate(0f, y, 0f).rotY(t * 0.4f);
        b.band(0f, 0f, 0f, r, 0.022f, 0.018f, 48);
        b.band(0f, 0.035f, 0f, r * 0.98f, 0.01f, 0.006f, 48);
        int n = 14;
        for (int i = 0; i < n; i++) {
            float a = (float) (i * Math.PI * 2 / n);
            boolean tall = i % 2 == 0;
            float h = (tall ? 0.21f : 0.1f) * (0.9f + 0.1f * (float) Math.sin(t * 3f + i));
            b.push().rotY(-a).translate(r, 0.01f, 0f).rotY((float) Math.PI / 2f);
            b.blade(0f, 0f, 0f, h, tall ? 0.03f : 0.022f, 0.2f, 1f);
            b.pop();
            float cx = (float) Math.cos(a) * r;
            float cz = (float) Math.sin(a) * r;
            b.glow(cx, h + 0.01f, cz, tall ? 0.09f : 0.06f, 1f, 1f);
            b.glow(cx, 0.02f, cz, 0.2f, 0.5f, 0.5f);
        }
        b.pop();
        b.glow(0f, y + 0.06f, 0f, 0.65f, 0.5f, 0.25f + 0.06f * (float) Math.sin(t * 2f));
    }
}
