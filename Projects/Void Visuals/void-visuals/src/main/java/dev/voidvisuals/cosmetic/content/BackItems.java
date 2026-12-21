package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.style;

/** Four back items, worn on the back of the torso (z -0.13 in body space). */
final class BackItems {
    private BackItems() {
    }

    static void register(List<Cosmetic> out) {
        out.add(new Cosmetic("back_katana", "Katana", Slot.BACK, Anchor.BODY,
                style(Material.METALLIC, 0xFFDADAE0, 0xFF1C1C22, 0xFFC0182B), BackItems::katana));
        out.add(new Cosmetic("back_quiver", "Quiver", Slot.BACK, Anchor.BODY,
                style(Material.SOLID, 0xFF7A4A24, 0xFF3A220F, 0xFFEDEDF0), BackItems::quiver));
        out.add(new Cosmetic("back_jetpack", "Jetpack", Slot.BACK, Anchor.BODY,
                style(Material.METALLIC, 0xFF8A8A93, 0xFF2A2A31, 0xFFFF8A2A), BackItems::jetpack));
        out.add(new Cosmetic("back_backpack", "Backpack", Slot.BACK, Anchor.BODY,
                style(Material.SOLID, 0xFF2F6B4F, 0xFF173A2A, 0xFFFFC53D), BackItems::backpack));
    }

    private static void katana(Brush b, Pose p) {
        b.push().translate(0f, -0.35f, -0.19f).rotZ(0.7f);
        b.box(0f, -0.38f, 0f, 0.022f, 0.13f, 0.018f, 0.9f);            // handle
        b.box(0f, -0.24f, 0f, 0.06f, 0.012f, 0.05f, 1f);              // guard
        b.box(0f, 0.12f, 0f, 0.028f, 0.35f, 0.012f, 0f);              // sheathed blade
        b.box(0f, 0.48f, 0f, 0.02f, 0.02f, 0.01f, 0.5f);
        b.pop();
    }

    private static void quiver(Brush b, Pose p) {
        b.push().translate(0.05f, -0.4f, -0.21f).rotZ(-0.35f);
        b.cylinder(0f, -0.28f, 0f, 0.075f, 0.085f, 0.56f, 12, true, 0f, 0.3f);
        b.band(0f, 0.2f, 0f, 0.088f, 0.012f, 0.03f, 12);
        for (int i = 0; i < 5; i++) {
            float ox = (i - 2) * 0.025f;
            float oz = (i % 2) * 0.02f - 0.01f;
            b.box(ox, 0.36f, oz, 0.006f, 0.1f, 0.006f, 0.5f);
            b.push().translate(ox, 0.45f, oz);
            b.tri(-0.025f, -0.05f, 0f, 0.025f, -0.05f, 0f, 0f, 0.03f, 0f, 1f, 1f, 1f);
            b.pop();
        }
        b.pop();
    }

    private static void jetpack(Brush b, Pose p) {
        b.box(0f, -0.3f, -0.18f, 0.1f, 0.14f, 0.045f, 0.5f);
        float t = p.time * b.style().speed;
        boolean boost = p.lift > 0.05f;
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 0.1f;
            b.cylinder(x, -0.5f, -0.22f, 0.065f, 0.065f, 0.36f, 12, true, 0.2f, 0.6f);
            b.cone(x, -0.5f, -0.22f, 0.05f, -0.06f, 10, 0.8f, 1f);
            // Particle flame: a short flickering column of glows under each tank.
            int n = boost ? 7 : 4;
            for (int i = 0; i < n; i++) {
                float f = (i + Kit.fract(t * 4f + i * 0.37f + s)) / n;
                float y = -0.58f - f * (boost ? 0.45f : 0.22f);
                float jitter = 0.012f * (float) Math.sin(t * 30f + i * 3f);
                b.glow(x + jitter, y, -0.22f, 0.07f * (1f - f * 0.7f), 0.9f + f * 0.1f, 1f - f);
            }
        }
    }

    private static void backpack(Brush b, Pose p) {
        b.box(0f, -0.36f, -0.21f, 0.2f, 0.25f, 0.08f, 0f);
        b.box(0f, -0.48f, -0.3f, 0.14f, 0.09f, 0.025f, 0.5f);
        b.box(0f, -0.13f, -0.21f, 0.12f, 0.015f, 0.05f, 1f);
        for (int s = -1; s <= 1; s += 2) {
            b.box(s * 0.13f, -0.2f, -0.135f, 0.025f, 0.2f, 0.006f, 0.5f);
        }
    }
}
