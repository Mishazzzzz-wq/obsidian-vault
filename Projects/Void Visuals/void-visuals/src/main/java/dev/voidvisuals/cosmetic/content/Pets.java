package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

import static dev.voidvisuals.cosmetic.content.Kit.style;

/** Four companions. The renderer moves the pet smoothly toward a spot by your shoulder (Pose.petX/Y/Z). */
final class Pets {
    private Pets() {
    }

    static void register(List<Cosmetic> out) {
        out.add(new Cosmetic("pet_orb", "Companion Orb", Slot.PETS, Anchor.WORLD,
                style(Material.GLOW, 0xFF8B7CFF, 0xFF4FE3FF, 0xFFFFFFFF), (b, p) -> at(b, p, Pets::orb)));
        out.add(new Cosmetic("pet_dragon", "Mini Dragon", Slot.PETS, Anchor.WORLD,
                style(Material.METALLIC, 0xFF2FBF71, 0xFF0F5A33, 0xFFFFE066), (b, p) -> at(b, p, Pets::dragon)));
        out.add(new Cosmetic("pet_ghost", "Ghost", Slot.PETS, Anchor.WORLD,
                style(Material.GLASS, 0xFFF3F3FF, 0xFFBFC7FF, 0xFF111114), (b, p) -> at(b, p, Pets::ghost)));
        out.add(new Cosmetic("pet_cube", "Cube Buddy", Slot.PETS, Anchor.WORLD,
                style(Material.GRADIENT, 0xFFFFC53D, 0xFFFF7A3D, 0xFF111114), (b, p) -> at(b, p, Pets::cube)));
    }

    private static void at(Brush b, Pose p, Cosmetic.Drawer body) {
        float bob = (float) Math.sin(p.time * 2.4f) * 0.05f;
        b.push().translate(p.petX, p.petY + bob, p.petZ).rotY((float) Math.toRadians(-p.petYaw)).scale(0.6f);
        body.draw(b, p);
        b.pop();
    }

    private static void orb(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        b.sphere(0f, 0f, 0f, 0.14f, 6, 10, 0.3f);
        b.glow(0f, 0f, 0f, 0.35f, 0.5f, 0.6f);
        b.push().rotX(0.5f).rotY(t * 2f);
        b.ring(0f, 0f, 0f, 0.24f, 0.02f, 24);
        b.pop();
        b.push().rotZ(0.6f).rotY(-t * 1.6f);
        b.ring(0f, 0f, 0f, 0.28f, 0.015f, 24);
        b.pop();
    }

    private static void dragon(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        b.box(0f, 0f, 0f, 0.09f, 0.08f, 0.16f, 0.2f);                // body
        b.box(0f, 0.08f, 0.2f, 0.07f, 0.07f, 0.08f, 0.2f);           // head
        b.box(0f, 0.04f, 0.3f, 0.04f, 0.03f, 0.04f, 0.3f);           // snout
        for (int s = -1; s <= 1; s += 2) {
            b.cone(s * 0.04f, 0.15f, 0.17f, 0.02f, 0.08f, 5, 1f, 1f); // horns
            b.box(s * 0.03f, 0.1f, 0.281f, 0.012f, 0.012f, 0.002f, 1f); // eyes
            float flap = (float) Math.sin(t * 9f) * 0.6f;
            b.push().translate(s * 0.09f, 0.06f, 0f).rotZ(s * (0.4f + flap));
            b.tri(0f, 0f, 0.1f, s * 0.35f, 0.05f, 0f, 0f, 0f, -0.12f, 0.5f, 0.8f, 0.5f);
            b.pop();
        }
        // Tail: a few shrinking boxes curling with time.
        b.push().translate(0f, 0f, -0.16f);
        for (int k = 0; k < 4; k++) {
            b.rotY((float) Math.sin(t * 2f + k) * 0.3f);
            float w = 0.05f - k * 0.01f;
            b.box(0f, 0f, -0.05f, w, w, 0.05f, 0.2f + k * 0.1f);
            b.translate(0f, 0f, -0.09f);
        }
        b.pop();
    }

    private static void ghost(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        b.sphere(0f, 0.08f, 0f, 0.16f, 6, 12, 0.2f);
        int n = 12;
        for (int i = 0; i < n; i++) {
            float a0 = (float) (i * Math.PI * 2 / n);
            float a1 = (float) ((i + 1) * Math.PI * 2 / n);
            float w0 = -0.2f - 0.04f * (float) Math.sin(t * 4f + i);
            float w1 = -0.2f - 0.04f * (float) Math.sin(t * 4f + i + 1);
            b.quad((float) Math.cos(a0) * 0.16f, 0.08f, (float) Math.sin(a0) * 0.16f,
                    (float) Math.cos(a1) * 0.16f, 0.08f, (float) Math.sin(a1) * 0.16f,
                    (float) Math.cos(a1) * 0.13f, w1, (float) Math.sin(a1) * 0.13f,
                    (float) Math.cos(a0) * 0.13f, w0, (float) Math.sin(a0) * 0.13f, 0.2f, 0.2f, 0.5f, 0.5f);
        }
        b.push().translate(0f, 0f, 0.005f);
        b.box(-0.055f, 0.12f, 0.15f, 0.025f, 0.035f, 0.01f, 1f);
        b.box(0.055f, 0.12f, 0.15f, 0.025f, 0.035f, 0.01f, 1f);
        b.pop();
    }

    private static void cube(Brush b, Pose p) {
        float t = p.time * b.style().speed;
        float hop = Math.abs((float) Math.sin(t * 3f)) * 0.08f;
        float squash = 1f - hop * 0.8f;
        b.push().translate(0f, hop, 0f).scale(1f + hop * 0.5f, squash, 1f + hop * 0.5f);
        b.box(0f, 0f, 0f, 0.15f, 0.15f, 0.15f, 0.3f);
        b.box(-0.06f, 0.04f, 0.152f, 0.025f, 0.035f, 0.002f, 1f);
        b.box(0.06f, 0.04f, 0.152f, 0.025f, 0.035f, 0.002f, 1f);
        b.box(0f, -0.05f, 0.152f, 0.04f, 0.01f, 0.002f, 1f);
        b.pop();
    }
}
