package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.style;

/** Eight original hats, drawn procedurally on the head (which spans y 0..0.5 in head space). */
final class Hats {
    private Hats() {
    }

    static void register(List<Cosmetic> out) {
        out.add(new Cosmetic("china_hat", "China Hat", Slot.HATS, Anchor.HEAD,
                style(Material.GRADIENT, 0xFF8B7CFF, 0xFF4A3FB0, 0xFFFFFFFF), Hats::chinaHat));
        out.add(new Cosmetic("crown", "Crown", Slot.HATS, Anchor.HEAD,
                style(Material.METALLIC, 0xFFFFC53D, 0xFF9A6400, 0xFFFFF4C2), Hats::crown));
        out.add(new Cosmetic("halo_crown", "Halo Crown", Slot.HATS, Anchor.HEAD,
                style(Material.GLOW, 0xFFFFE08A, 0xFFFFB347, 0xFFFFFFFF), Hats::haloCrown));
        out.add(new Cosmetic("top_hat", "Top Hat", Slot.HATS, Anchor.HEAD,
                style(Material.SOLID, 0xFF1C1C22, 0xFF0E0E11, 0xFF8B7CFF), Hats::topHat));
        out.add(new Cosmetic("beanie", "Beanie", Slot.HATS, Anchor.HEAD,
                style(Material.SOLID, 0xFF5FB8FF, 0xFF2A5F99, 0xFFFFFFFF), Hats::beanie));
        out.add(new Cosmetic("cat_ears", "Cat Ears", Slot.HATS, Anchor.HEAD,
                style(Material.SOLID, 0xFF2A2A31, 0xFF111114, 0xFFFF8AB8), Hats::catEars));
        out.add(new Cosmetic("devil_horns", "Devil Horns", Slot.HATS, Anchor.HEAD,
                style(Material.METALLIC, 0xFFC0182B, 0xFF4A0610, 0xFFFF8A8A), Hats::devilHorns));
        out.add(new Cosmetic("floating_ring", "Floating Ring", Slot.HATS, Anchor.HEAD,
                style(Material.HOLOGRAPHIC, 0xFF4FE3FF, 0xFF7A5CFF, 0xFFFFFFFF), Hats::floatingRing));
    }

    private static void chinaHat(Brush b, Pose p) {
        b.cone(0f, 0.5f, 0f, 0.55f, 0.3f, 32, 1f, 0f);
        b.band(0f, 0.48f, 0f, 0.55f, 0.04f, 0.02f, 32);
    }

    private static void crown(Brush b, Pose p) {
        b.band(0f, 0.48f, 0f, 0.27f, 0.03f, 0.09f, 24);
        for (int i = 0; i < 6; i++) {
            float a = (float) (i * Math.PI / 3);
            float x = (float) Math.cos(a) * 0.27f;
            float z = (float) Math.sin(a) * 0.27f;
            b.cone(x, 0.57f, z, 0.045f, 0.13f, 6, 0.3f, 1f);
            b.glow(x, 0.53f, z, 0.05f, i / 6f, 0.9f);
        }
    }

    private static void haloCrown(Brush b, Pose p) {
        crown(b, p);
        float t = p.time * b.style().speed;
        float bob = (float) Math.sin(t * 2f) * 0.02f;
        b.band(0f, 0.78f + bob, 0f, 0.3f, 0.05f, 0.02f, 40);
        for (int i = 0; i < 10; i++) {
            float a = (float) (i / 10.0 * Math.PI * 2 + t * 0.8);
            b.glow((float) Math.cos(a) * 0.3f, 0.79f + bob, (float) Math.sin(a) * 0.3f, 0.08f, i / 10f, 0.7f);
        }
    }

    private static void topHat(Brush b, Pose p) {
        b.cylinder(0f, 0.49f, 0f, 0.42f, 0.42f, 0.025f, 28, true, 0f, 0.1f);
        b.cylinder(0f, 0.5f, 0f, 0.25f, 0.27f, 0.44f, 24, true, 0.1f, 0.9f);
        b.band(0f, 0.53f, 0f, 0.262f, 0.012f, 0.07f, 24);
    }

    private static void beanie(Brush b, Pose p) {
        b.push().translate(0f, 0.36f, 0f).scale(1f, 0.8f, 1f);
        b.sphere(0f, 0f, 0f, 0.3f, 8, 16, 0.2f);
        b.pop();
        b.band(0f, 0.36f, 0f, 0.3f, 0.03f, 0.08f, 20);
        float bob = (float) Math.sin(p.time * 3f * b.style().speed) * 0.015f;
        b.sphere(0f, 0.63f + bob, 0f, 0.07f, 5, 8, 0.9f);
    }

    private static void catEars(Brush b, Pose p) {
        float twitch = (float) Math.max(0, Math.sin(p.time * 1.7f * b.style().speed)) * 0.15f;
        for (int side = -1; side <= 1; side += 2) {
            b.push().translate(side * 0.16f, 0.48f, 0.02f).rotZ(side * (0.25f + twitch)).rotX(-0.15f);
            b.quad(-0.1f, 0f, 0.04f, 0.1f, 0f, 0.04f, 0f, 0.2f, 0f, 0f, 0.2f, 0f, 0f, 0f, 1f, 1f);
            b.quad(-0.1f, 0f, -0.04f, 0f, 0.2f, 0f, 0f, 0.2f, 0f, 0.1f, 0f, -0.04f, 0f, 1f, 1f, 0f);
            b.tri(-0.1f, 0f, 0.04f, -0.1f, 0f, -0.04f, 0f, 0.2f, 0f, 0f, 0f, 1f);
            b.tri(0.1f, 0f, 0.04f, 0f, 0.2f, 0f, 0.1f, 0f, -0.04f, 0f, 1f, 0f);
            b.pop();
        }
    }

    private static void devilHorns(Brush b, Pose p) {
        for (int side = -1; side <= 1; side += 2) {
            b.push().translate(side * 0.17f, 0.47f, 0.08f);
            float r = 0.06f;
            float x = 0f;
            float y = 0f;
            for (int k = 0; k < 5; k++) {
                float nr = r * 0.72f;
                float nx = x + side * 0.035f;
                float ny = y + 0.06f;
                b.push().translate(x, y, 0f).rotZ(-side * 0.35f * k);
                b.cylinder(0f, 0f, 0f, r, nr, 0.065f, 8, false, k / 5f, (k + 1) / 5f);
                b.pop();
                x = nx;
                y = ny;
                r = nr;
            }
            b.cone(x, y, 0f, r, 0.06f, 8, 0.9f, 1f);
            b.pop();
        }
    }

    private static void floatingRing(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        b.push().translate(0f, 0.85f + (float) Math.sin(t * 1.6f) * 0.03f, 0f).rotX(0.35f).rotY(t * 1.2f);
        b.band(0f, 0f, 0f, 0.26f, 0.035f, 0.03f, 36);
        for (int i = 0; i < 3; i++) {
            float a = (float) (i * Math.PI * 2 / 3 + t * 2.5f);
            b.glow((float) Math.cos(a) * 0.26f, 0.015f, (float) Math.sin(a) * 0.26f, 0.07f, i / 3f, 0.9f);
        }
        b.pop();
    }
}
