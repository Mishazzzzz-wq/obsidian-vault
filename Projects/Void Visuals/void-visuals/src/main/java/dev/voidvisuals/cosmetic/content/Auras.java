package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.fract;
import static dev.voidvisuals.cosmetic.content.Kit.rand;
import static dev.voidvisuals.cosmetic.content.Kit.style;

/** Seven auras around the feet and body. Particles are deterministic functions of time: no state, no allocation. */
final class Auras {
    private Auras() {
    }

    static void register(List<Cosmetic> out) {
        out.add(new Cosmetic("aura_flame", "Flame Ring", Slot.AURAS, Anchor.WORLD,
                style(Material.GLOW, 0xFFFF6A00, 0xFFFFE066, 0xFFFF2A00), Auras::flameRing));
        out.add(new Cosmetic("aura_orbs", "Orbiting Orbs", Slot.AURAS, Anchor.WORLD,
                style(Material.GLOW, 0xFF8B7CFF, 0xFF4FE3FF, 0xFFFFFFFF), Auras::orbs));
        out.add(new Cosmetic("aura_snow", "Snow", Slot.AURAS, Anchor.WORLD,
                style(Material.GLOW, 0xFFFFFFFF, 0xFFBFEFFF, 0xFFFFFFFF), Auras::snow));
        out.add(new Cosmetic("aura_hearts", "Hearts", Slot.AURAS, Anchor.WORLD,
                style(Material.SOLID, 0xFFFF4F7A, 0xFFFF8AB8, 0xFFFFFFFF), Auras::hearts));
        out.add(new Cosmetic("aura_lightning", "Lightning Arcs", Slot.AURAS, Anchor.WORLD,
                style(Material.GLOW, 0xFF9FD8FF, 0xFF4F7AFF, 0xFFFFFFFF), Auras::lightning));
        out.add(new Cosmetic("aura_glyph", "Ground Glyph", Slot.AURAS, Anchor.WORLD,
                style(Material.GLOW, 0xFF8B7CFF, 0xFF2A1B6B, 0xFFFFFFFF), Auras::glyph));
        out.add(new Cosmetic("aura_trail", "Spirit Trail", Slot.AURAS, Anchor.WORLD,
                style(Material.GLOW, 0xFF4FFFE0, 0xFF1E8FA8, 0xFFFFFFFF), Auras::spiritTrail));
    }

    private static void flameRing(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        int n = 16;
        for (int i = 0; i < n; i++) {
            float a = (float) (i * Math.PI * 2 / n + t * 0.6f);
            float r = 0.55f;
            float h = 0.25f + 0.12f * (float) Math.sin(t * 6f + i * 1.7f);
            b.push().translate((float) Math.cos(a) * r, 0.02f, (float) Math.sin(a) * r).rotY(-a + (float) Math.PI / 2f);
            b.blade(0f, 0f, 0.02f * (float) Math.sin(t * 5f + i), h, 0.05f, 0f, 1f);
            b.pop();
            if (i % 2 == 0) {
                float f = fract(t * 0.8f + rand(i) );
                b.glow((float) Math.cos(a) * r, 0.1f + f * 0.6f, (float) Math.sin(a) * r, 0.05f * (1f - f), 1f, 1f - f);
            }
        }
    }

    private static void orbs(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        for (int i = 0; i < 4; i++) {
            float a = (float) (t * 1.4f + i * Math.PI / 2);
            float y = 1.0f + 0.35f * (float) Math.sin(t * 1.1f + i * 1.3f);
            float x = (float) Math.cos(a) * 0.65f;
            float z = (float) Math.sin(a) * 0.65f;
            b.sphere(x, y, z, 0.06f, 5, 8, i / 4f);
            b.glow(x, y, z, 0.16f, i / 4f, 0.7f);
            for (int k = 1; k <= 4; k++) {
                float ta = a - k * 0.12f;
                b.glow((float) Math.cos(ta) * 0.65f, y, (float) Math.sin(ta) * 0.65f, 0.08f - k * 0.012f, i / 4f, 0.4f - k * 0.08f);
            }
        }
    }

    private static void snow(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        for (int i = 0; i < 40; i++) {
            float fall = fract(t * (0.15f + rand(i) * 0.1f) + rand(i * 7));
            float a = rand(i * 13) * 6.283f + t * 0.2f;
            float r = 0.4f + rand(i * 3) * 0.6f;
            float y = 2.6f - fall * 2.6f;
            float sway = 0.05f * (float) Math.sin(t * 2f + i);
            b.glow((float) Math.cos(a) * r + sway, y, (float) Math.sin(a) * r, 0.035f + rand(i * 5) * 0.025f, rand(i), 0.9f * Math.min(1f, (1f - fall) * 4f));
        }
    }

    private static void hearts(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        for (int i = 0; i < 7; i++) {
            float f = fract(t * 0.3f + i / 7f);
            float a = i * 0.9f + t * 0.3f;
            float r = 0.6f;
            float s = 0.09f * (1f - f * 0.5f);
            b.push().translate((float) Math.cos(a) * r, 0.3f + f * 1.8f, (float) Math.sin(a) * r).rotY(t + i).scale(s);
            heart(b, i / 7f);
            b.pop();
        }
    }

    /** A flat heart, about 2 units wide, in the XY plane. */
    private static void heart(Brush b, float u) {
        int n = 10;
        for (int side = -1; side <= 1; side += 2) {
            float cx = side * 0.5f;
            for (int i = 0; i < n; i++) {
                float a0 = (float) (i * Math.PI * 2 / n);
                float a1 = (float) ((i + 1) * Math.PI * 2 / n);
                b.tri(cx, 0.4f, 0f, cx + (float) Math.cos(a0) * 0.55f, 0.4f + (float) Math.sin(a0) * 0.55f, 0f,
                        cx + (float) Math.cos(a1) * 0.55f, 0.4f + (float) Math.sin(a1) * 0.55f, 0f, u, u, u);
            }
        }
        b.tri(-1.02f, 0.25f, 0f, 1.02f, 0.25f, 0f, 0f, -1f, 0f, u, u, u);
    }

    private static void lightning(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        int tick = (int) (t * 12f);
        for (int arc = 0; arc < 3; arc++) {
            if (rand(arc * 17 + tick) < 0.35f) {
                continue;
            }
            float a = rand(arc * 5 + tick * 3) * 6.283f;
            float a2 = a + 1f + rand(arc + tick) * 1.5f;
            float x0 = (float) Math.cos(a) * 0.5f;
            float z0 = (float) Math.sin(a) * 0.5f;
            float y0 = 0.2f + rand(arc * 11 + tick) * 1.4f;
            float x1 = (float) Math.cos(a2) * 0.5f;
            float z1 = (float) Math.sin(a2) * 0.5f;
            float y1 = 0.2f + rand(arc * 19 + tick) * 1.4f;
            float px = x0;
            float py = y0;
            float pz = z0;
            int seg = 6;
            for (int k = 1; k <= seg; k++) {
                float f = k / (float) seg;
                float jx = k == seg ? 0f : (rand(k * 7 + tick + arc) - 0.5f) * 0.15f;
                float jy = k == seg ? 0f : (rand(k * 13 + tick + arc) - 0.5f) * 0.15f;
                float nx = x0 + (x1 - x0) * f + jx;
                float ny = y0 + (y1 - y0) * f + jy;
                float nz = z0 + (z1 - z0) * f;
                bolt(b, px, py, pz, nx, ny, nz);
                px = nx;
                py = ny;
                pz = nz;
            }
            b.glow(x0, y0, z0, 0.1f, 1f, 0.8f);
            b.glow(x1, y1, z1, 0.1f, 1f, 0.8f);
        }
    }

    private static void bolt(Brush b, float x0, float y0, float z0, float x1, float y1, float z1) {
        float w = 0.012f;
        b.quad(x0 - w, y0, z0, x1 - w, y1, z1, x1 + w, y1, z1, x0 + w, y0, z0, 0.5f, 0.5f, 0.5f, 0.5f);
        b.quad(x0, y0 - w, z0, x1, y1 - w, z1, x1, y1 + w, z1, x0, y0 + w, z0, 0.5f, 0.5f, 0.5f, 0.5f);
    }

    private static void glyph(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        b.ring(0f, 0.02f, 0f, 0.9f, 0.025f, 48);
        b.ring(0f, 0.02f, 0f, 0.7f, 0.015f, 40);
        b.push().translate(0f, 0.021f, 0f).rotY(t * 0.5f);
        for (int i = 0; i < 12; i++) {
            float a = (float) (i * Math.PI / 6);
            float r0 = 0.72f;
            float r1 = 0.88f;
            b.push().rotY(a);
            b.quad(r0, 0f, -0.012f, r1, 0f, -0.012f, r1, 0f, 0.012f, r0, 0f, 0.012f, i / 12f, i / 12f, i / 12f, i / 12f);
            if (i % 3 == 0) {
                b.quad(0.76f, 0f, -0.04f, 0.84f, 0f, -0.04f, 0.84f, 0f, 0.04f, 0.76f, 0f, 0.04f, 1f, 1f, 1f, 1f);
            }
            b.pop();
        }
        b.pop();
        // Inner hexagram, counter-rotating.
        b.push().translate(0f, 0.022f, 0f).rotY(-t * 0.8f);
        for (int tri = 0; tri < 2; tri++) {
            for (int i = 0; i < 3; i++) {
                float a0 = (float) (i * Math.PI * 2 / 3 + tri * Math.PI / 3);
                float a1 = (float) ((i + 1) * Math.PI * 2 / 3 + tri * Math.PI / 3);
                float r = 0.62f;
                bolt(b, (float) Math.cos(a0) * r, 0f, (float) Math.sin(a0) * r, (float) Math.cos(a1) * r, 0f, (float) Math.sin(a1) * r);
            }
        }
        b.pop();
        b.glow(0f, 0.05f, 0f, 0.5f, 0.5f, 0.25f + 0.1f * (float) Math.sin(t * 2f));
    }

    /** Two glowing ribbons that spiral around the body, each thinning out behind a bright head. */
    private static void spiritTrail(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        for (int k = 0; k < 2; k++) {
            float off = k * (float) Math.PI;
            float tilt = k == 0 ? 0.35f : -0.25f;
            int seg = 30;
            float pxp = 0f;
            float pyp = 0f;
            float pzp = 0f;
            for (int i = 0; i <= seg; i++) {
                float f = i / (float) seg;
                float a = t * 2.1f + off - f * 2.6f;
                float r = 0.7f + 0.06f * (float) Math.sin(a * 2f);
                float x = (float) Math.cos(a) * r;
                float z = (float) Math.sin(a) * r;
                float y = 1.0f + (float) Math.sin(a) * tilt + 0.25f * (float) Math.sin(t * 1.3f + off - f * 1.5f);
                if (i > 0) {
                    float w = 0.05f * (1f - f) + 0.004f;
                    b.quad(pxp, pyp - w, pzp, x, y - w, z, x, y + w, z, pxp, pyp + w, pzp, f, f, f, f);
                    b.quad(pxp - w * 0.5f, pyp, pzp - w * 0.5f, x - w * 0.5f, y, z - w * 0.5f,
                            x + w * 0.5f, y, z + w * 0.5f, pxp + w * 0.5f, pyp, pzp + w * 0.5f, f, f, f, f);
                }
                if (i % 3 == 0) {
                    b.glow(x, y, z, 0.14f * (1f - f) + 0.03f, f, 0.55f * (1f - f));
                }
                pxp = x;
                pyp = y;
                pzp = z;
            }
            float ha = t * 2.1f + off;
            float hx = (float) Math.cos(ha) * (0.7f + 0.06f * (float) Math.sin(ha * 2f));
            float hz = (float) Math.sin(ha) * (0.7f + 0.06f * (float) Math.sin(ha * 2f));
            float hy = 1.0f + (float) Math.sin(ha) * tilt + 0.25f * (float) Math.sin(t * 1.3f + off);
            b.glow(hx, hy, hz, 0.2f, 0f, 0.9f);
            for (int s = 0; s < 5; s++) {
                float fl = fract(t * 0.9f + rand(s + k * 11));
                float sa = ha - 0.3f - rand(s * 7 + k) * 1.8f;
                b.glow((float) Math.cos(sa) * 0.72f, hy - 0.1f - fl * 0.5f, (float) Math.sin(sa) * 0.72f,
                        0.035f, 1f, 0.8f * (1f - fl));
            }
        }
    }
}
