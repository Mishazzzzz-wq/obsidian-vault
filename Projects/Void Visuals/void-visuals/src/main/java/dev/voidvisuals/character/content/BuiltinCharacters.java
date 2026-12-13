package dev.voidvisuals.character.content;

import dev.voidvisuals.character.BuiltinCharacter;
import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.Ink;
import dev.voidvisuals.character.Part;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Style;
import java.util.List;

/**
 * The built-in characters. All are original designs made from simple shapes.
 *
 * <p>Part-local spaces (blocks; +Y up, +Z forward, +X the wearer's left): the head and body pivot
 * at the neck (head spans y 0..0.5, body y -0.75..0); arms pivot at the shoulder and hang to
 * y -0.625 (right arm centered at x -0.0625, left at +0.0625); legs pivot at the hip and hang to
 * y -0.75.
 */
public final class BuiltinCharacters {
    private BuiltinCharacters() {
    }

    public static void register(List<CharacterModel> out) {
        out.add(ironTyrant());
        out.add(seaSponge());
        out.add(voidKnight());
        out.add(neonNinja());
        out.add(roboUnit());
        out.add(shadowWraith());
    }

    private static Style style(Material m, int p, int s, int a) {
        return new Style().colors(m, p, s, a);
    }

    // ------------------------------------------------------------------ Iron Tyrant

    /** Armored, masked ruler in a hooded green cloak. */
    private static CharacterModel ironTyrant() {
        Style st = style(Material.METALLIC, 0xFF8E949C, 0xFF2E6B3B, 0xFFB8F5C8);
        st.glow = 0.4f;
        return new BuiltinCharacter("iron_tyrant", "Iron Tyrant", "Armored masked ruler with a hooded green cloak", st)
                .part(Part.HEAD, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, 0.25f, 0f, 0.255f, 0.255f, 0.255f, 0.5f);
                    // Riveted face mask with a brow ridge and slit eyes.
                    Ink.dark(b);
                    b.box(0f, 0.2f, 0.262f, 0.2f, 0.17f, 0.012f, 0.3f);
                    Ink.p(b);
                    b.box(0f, 0.31f, 0.28f, 0.21f, 0.025f, 0.02f, 0.8f);
                    b.box(0f, 0.12f, 0.285f, 0.04f, 0.09f, 0.02f, 0.8f);
                    Ink.a(b);
                    b.box(-0.1f, 0.255f, 0.279f, 0.055f, 0.016f, 0.006f, 1f);
                    b.box(0.1f, 0.255f, 0.279f, 0.055f, 0.016f, 0.006f, 1f);
                    b.glow(-0.1f, 0.255f, 0.29f, 0.07f, 1f, 0.8f);
                    b.glow(0.1f, 0.255f, 0.29f, 0.07f, 1f, 0.8f);
                    // Hood over the top and back.
                    Ink.s(b);
                    b.box(0f, 0.53f, -0.03f, 0.29f, 0.035f, 0.29f, 0.2f);
                    b.box(0f, 0.26f, -0.29f, 0.29f, 0.29f, 0.03f, 0.2f);
                    b.box(-0.29f, 0.26f, -0.03f, 0.03f, 0.29f, 0.27f, 0.2f);
                    b.box(0.29f, 0.26f, -0.03f, 0.03f, 0.29f, 0.27f, 0.2f);
                })
                .part(Part.BODY, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, -0.375f, 0f, 0.26f, 0.375f, 0.135f, 0.5f);
                    // Chest plate, belt and buckle.
                    Ink.dark(b);
                    b.box(0f, -0.2f, 0.14f, 0.2f, 0.16f, 0.015f, 0.4f);
                    b.box(0f, -0.62f, 0f, 0.27f, 0.04f, 0.145f, 0.3f);
                    Ink.a(b);
                    b.box(0f, -0.62f, 0.15f, 0.04f, 0.03f, 0.01f, 1f);
                    // Cloak hanging from the shoulders, swaying a little.
                    Ink.s(b);
                    b.push();
                    b.translate(0f, -0.02f, -0.15f).rotX(0.14f + 0.04f * (float) Math.sin(t * 1.7f));
                    b.box(0f, -0.62f, -0.02f, 0.33f, 0.62f, 0.02f, 0.2f);
                    b.pop();
                    b.box(0f, -0.02f, -0.02f, 0.34f, 0.03f, 0.17f, 0.2f);
                })
                .part(Part.RIGHT_ARM, (b, t) -> tyrantArm(b, -1f))
                .part(Part.LEFT_ARM, (b, t) -> tyrantArm(b, 1f))
                .part(Part.RIGHT_LEG, (b, t) -> tyrantLeg(b))
                .part(Part.LEFT_LEG, (b, t) -> tyrantLeg(b));
    }

    private static void tyrantArm(Brush b, float side) {
        float cx = 0.0625f * side;
        Ink.p(b);
        b.box(cx, -0.25f, 0f, 0.13f, 0.375f, 0.13f, 0.5f);
        // Pauldron and gauntlet.
        Ink.dark(b);
        b.box(cx + 0.02f * side, 0.06f, 0f, 0.17f, 0.08f, 0.16f, 0.4f);
        b.box(cx, -0.52f, 0f, 0.15f, 0.11f, 0.15f, 0.4f);
        Ink.s(b);
        b.box(cx, -0.14f, 0f, 0.135f, 0.03f, 0.135f, 0.2f);
    }

    private static void tyrantLeg(Brush b) {
        Ink.p(b);
        b.box(0f, -0.375f, 0f, 0.13f, 0.375f, 0.13f, 0.5f);
        Ink.dark(b);
        b.box(0f, -0.35f, 0.135f, 0.1f, 0.08f, 0.012f, 0.4f);
        b.box(0f, -0.7f, 0.03f, 0.14f, 0.06f, 0.16f, 0.4f);
    }

    // ------------------------------------------------------------------ Sea Sponge Buddy

    /** A goofy coral sponge block with eyes on stalks and little flipper feet. */
    private static CharacterModel seaSponge() {
        Style st = style(Material.SOLID, 0xFFFF9F5A, 0xFF3BB7A8, 0xFFFFFFFF);
        return new BuiltinCharacter("sea_sponge", "Sea Sponge Buddy", "A goofy coral sponge with eyes on stalks", st)
                .part(Part.HEAD, (b, t) -> {
                    // The big sponge block is the head, so it bobs and looks around.
                    Ink.p(b);
                    b.box(0f, 0.02f, 0f, 0.36f, 0.42f, 0.27f, 0.5f);
                    Ink.dark(b);
                    for (int i = 0; i < 14; i++) {
                        float px = -0.3f + 0.6f * Kit.rand(i * 3 + 1);
                        float py = -0.33f + 0.7f * Kit.rand(i * 3 + 2);
                        float r = 0.025f + 0.025f * Kit.rand(i * 3 + 3);
                        if (Math.abs(px) < 0.18f && py > -0.02f && py < 0.25f) {
                            continue;
                        }
                        b.box(px, py, 0.272f, r, r, 0.004f, 0.4f);
                    }
                    for (int i = 0; i < 6; i++) {
                        float pz = -0.22f + 0.44f * Kit.rand(i + 40);
                        float py = -0.33f + 0.66f * Kit.rand(i + 50);
                        b.box(i % 2 == 0 ? 0.362f : -0.362f, py, pz, 0.004f, 0.03f, 0.03f, 0.4f);
                    }
                    // Eye stalks wobbling on top.
                    for (int s = -1; s <= 1; s += 2) {
                        float wob = 0.08f * (float) Math.sin(t * 2.3f + s);
                        b.push();
                        b.translate(0.12f * s, 0.44f, 0.08f).rotZ(wob * s).rotX(0.15f);
                        Ink.p(b);
                        b.cylinder(0f, 0f, 0f, 0.035f, 0.03f, 0.2f, 8, false, 0.4f, 0.6f);
                        Ink.fixed(b, 0xFFFFFFFF);
                        b.sphere(0f, 0.26f, 0f, 0.085f, 6, 10, 1f);
                        Ink.fixed(b, 0xFF1B1B22);
                        b.sphere(0f, 0.27f, 0.065f, 0.035f, 4, 8, 0f);
                        b.pop();
                    }
                    // Big grin.
                    Ink.fixed(b, 0xFF5A1E1E);
                    b.box(0f, -0.08f, 0.274f, 0.15f, 0.035f, 0.004f, 0.1f);
                    Ink.fixed(b, 0xFFFFFFFF);
                    b.box(-0.05f, -0.06f, 0.279f, 0.03f, 0.018f, 0.003f, 1f);
                    b.box(0.05f, -0.06f, 0.279f, 0.03f, 0.018f, 0.003f, 1f);
                })
                .part(Part.BODY, (b, t) -> {
                    // Teal swim trunks with a stripe.
                    Ink.s(b);
                    b.box(0f, -0.55f, 0f, 0.3f, 0.17f, 0.22f, 0.5f);
                    Ink.a(b);
                    b.box(0f, -0.43f, 0f, 0.305f, 0.025f, 0.225f, 0.6f);
                })
                .part(Part.RIGHT_ARM, (b, t) -> spongeArm(b, -1f))
                .part(Part.LEFT_ARM, (b, t) -> spongeArm(b, 1f))
                .part(Part.RIGHT_LEG, (b, t) -> spongeLeg(b))
                .part(Part.LEFT_LEG, (b, t) -> spongeLeg(b));
    }

    private static void spongeArm(Brush b, float side) {
        float cx = 0.08f * side;
        Ink.p(b);
        b.box(cx, -0.3f, 0f, 0.035f, 0.3f, 0.035f, 0.5f);
        b.sphere(cx, -0.62f, 0f, 0.075f, 5, 8, 0.5f);
    }

    private static void spongeLeg(Brush b) {
        Ink.p(b);
        b.box(0f, -0.45f, 0f, 0.035f, 0.3f, 0.035f, 0.5f);
        Ink.s(b);
        b.box(0f, -0.73f, 0.08f, 0.09f, 0.025f, 0.16f, 0.5f);
    }

    // ------------------------------------------------------------------ Void Knight

    /** Dark plate armor with a horned helm and a glowing visor. */
    private static CharacterModel voidKnight() {
        Style st = style(Material.METALLIC, 0xFF2B2140, 0xFF7A5CFF, 0xFFC9B8FF);
        st.glow = 0.6f;
        return new BuiltinCharacter("void_knight", "Void Knight", "Horned plate armor with a glowing visor", st)
                .part(Part.HEAD, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, 0.25f, 0f, 0.26f, 0.26f, 0.26f, 0.5f);
                    Ink.dark(b);
                    b.box(0f, 0.5f, 0f, 0.05f, 0.04f, 0.27f, 0.3f);
                    // Visor slit.
                    Ink.s(b);
                    b.box(0f, 0.27f, 0.265f, 0.19f, 0.022f, 0.006f, 1f);
                    b.glow(0f, 0.27f, 0.29f, 0.2f, 1f, 0.7f);
                    // Curved horns.
                    Ink.dark(b);
                    for (int s = -1; s <= 1; s += 2) {
                        b.push();
                        b.translate(0.24f * s, 0.42f, 0f).rotZ(-0.9f * s);
                        b.cone(0f, 0f, 0f, 0.06f, 0.22f, 8, 0f, 1f);
                        b.pop();
                    }
                })
                .part(Part.BODY, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, -0.375f, 0f, 0.26f, 0.375f, 0.14f, 0.5f);
                    Ink.dark(b);
                    b.box(0f, -0.22f, 0.145f, 0.17f, 0.15f, 0.01f, 0.4f);
                    // Glowing core rune.
                    Ink.s(b);
                    b.push();
                    b.translate(0f, -0.22f, 0.158f).rotZ((float) Math.PI / 4f);
                    b.box(0f, 0f, 0f, 0.05f, 0.05f, 0.004f, 1f);
                    b.pop();
                    b.glow(0f, -0.22f, 0.18f, 0.16f + 0.03f * (float) Math.sin(t * 3f), 1f, 0.9f);
                    Ink.dark(b);
                    b.box(0f, -0.64f, 0f, 0.27f, 0.035f, 0.15f, 0.3f);
                })
                .part(Part.RIGHT_ARM, (b, t) -> knightArm(b, -1f))
                .part(Part.LEFT_ARM, (b, t) -> knightArm(b, 1f))
                .part(Part.RIGHT_LEG, (b, t) -> knightLeg(b))
                .part(Part.LEFT_LEG, (b, t) -> knightLeg(b));
    }

    private static void knightArm(Brush b, float side) {
        float cx = 0.0625f * side;
        Ink.p(b);
        b.box(cx, -0.25f, 0f, 0.125f, 0.375f, 0.125f, 0.5f);
        Ink.dark(b);
        // Layered pauldron with a spike.
        b.box(cx + 0.03f * side, 0.07f, 0f, 0.18f, 0.07f, 0.17f, 0.4f);
        b.box(cx + 0.05f * side, -0.02f, 0f, 0.16f, 0.04f, 0.15f, 0.4f);
        b.push();
        b.translate(cx + 0.12f * side, 0.12f, 0f).rotZ(-0.6f * side);
        b.cone(0f, 0f, 0f, 0.04f, 0.14f, 6, 0f, 1f);
        b.pop();
        Ink.s(b);
        b.box(cx, -0.45f, 0.128f, 0.06f, 0.012f, 0.004f, 1f);
    }

    private static void knightLeg(Brush b) {
        Ink.p(b);
        b.box(0f, -0.375f, 0f, 0.125f, 0.375f, 0.125f, 0.5f);
        Ink.dark(b);
        b.box(0f, -0.36f, 0.13f, 0.09f, 0.07f, 0.012f, 0.4f);
        b.box(0f, -0.71f, 0.03f, 0.135f, 0.05f, 0.16f, 0.4f);
    }

    // ------------------------------------------------------------------ Neon Ninja

    /** Black stealth suit with neon trim and trailing headband tails. */
    private static CharacterModel neonNinja() {
        Style st = style(Material.SOLID, 0xFF16161C, 0xFF00F0FF, 0xFFFF2BD6);
        st.glow = 0.7f;
        return new BuiltinCharacter("neon_ninja", "Neon Ninja", "Stealth suit with neon trim", st)
                .part(Part.HEAD, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, 0.25f, 0f, 0.25f, 0.25f, 0.25f, 0.5f);
                    // Glowing visor band.
                    Ink.s(b);
                    b.box(0f, 0.27f, 0.252f, 0.2f, 0.03f, 0.004f, 1f);
                    b.glow(-0.09f, 0.27f, 0.28f, 0.09f, 1f, 0.8f);
                    b.glow(0.09f, 0.27f, 0.28f, 0.09f, 1f, 0.8f);
                    // Headband with two tails that flutter behind.
                    Ink.a(b);
                    b.box(0f, 0.38f, 0f, 0.255f, 0.025f, 0.255f, 1f);
                    for (int s = -1; s <= 1; s += 2) {
                        float flap = 0.18f * (float) Math.sin(t * 6f + s * 1.3f);
                        b.push();
                        b.translate(0.06f * s, 0.38f, -0.255f).rotY(0.35f * s).rotX(-0.6f + flap);
                        b.quad(-0.025f, 0f, 0f, 0.025f, 0f, 0f, 0.02f, 0f, -0.32f, -0.02f, 0f, -0.32f, 1f, 1f, 0.6f, 0.6f);
                        b.pop();
                    }
                })
                .part(Part.BODY, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, -0.375f, 0f, 0.25f, 0.375f, 0.125f, 0.5f);
                    // Diagonal neon sash and belt.
                    Ink.s(b);
                    b.push();
                    b.translate(0f, -0.3f, 0.128f).rotZ(0.75f);
                    b.box(0f, 0f, 0f, 0.36f, 0.018f, 0.004f, 1f);
                    b.pop();
                    Ink.a(b);
                    b.box(0f, -0.62f, 0f, 0.255f, 0.025f, 0.13f, 1f);
                })
                .part(Part.RIGHT_ARM, (b, t) -> ninjaArm(b, -1f))
                .part(Part.LEFT_ARM, (b, t) -> ninjaArm(b, 1f))
                .part(Part.RIGHT_LEG, (b, t) -> ninjaLeg(b))
                .part(Part.LEFT_LEG, (b, t) -> ninjaLeg(b));
    }

    private static void ninjaArm(Brush b, float side) {
        float cx = 0.0625f * side;
        Ink.p(b);
        b.box(cx, -0.25f, 0f, 0.115f, 0.375f, 0.115f, 0.5f);
        Ink.s(b);
        b.box(cx, -0.5f, 0f, 0.12f, 0.015f, 0.12f, 1f);
        b.box(cx + 0.117f * side, -0.25f, 0f, 0.004f, 0.3f, 0.015f, 1f);
    }

    private static void ninjaLeg(Brush b) {
        Ink.p(b);
        b.box(0f, -0.375f, 0f, 0.12f, 0.375f, 0.12f, 0.5f);
        Ink.s(b);
        b.box(0f, -0.6f, 0f, 0.125f, 0.015f, 0.125f, 1f);
        Ink.a(b);
        b.box(0f, -0.3f, 0.122f, 0.05f, 0.012f, 0.004f, 1f);
    }

    // ------------------------------------------------------------------ Robo Unit

    /** Boxy robot with a screen face, antenna and piston limbs. */
    private static CharacterModel roboUnit() {
        Style st = style(Material.METALLIC, 0xFFD8DDE3, 0xFF3D8BFF, 0xFF7CFFB2);
        st.glow = 0.55f;
        return new BuiltinCharacter("robo_unit", "Robo Unit", "Boxy robot with a screen face and antenna", st)
                .part(Part.HEAD, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, 0.25f, 0f, 0.28f, 0.23f, 0.24f, 0.5f);
                    // Screen with blinking eyes.
                    Ink.fixed(b, 0xFF0B0F18);
                    b.box(0f, 0.25f, 0.243f, 0.21f, 0.16f, 0.004f, 0.2f);
                    boolean blink = (t % 4f) < 0.12f;
                    Ink.a(b);
                    float eh = blink ? 0.008f : 0.045f;
                    b.box(-0.09f, 0.28f, 0.249f, 0.04f, eh, 0.003f, 1f);
                    b.box(0.09f, 0.28f, 0.249f, 0.04f, eh, 0.003f, 1f);
                    b.box(0f, 0.17f, 0.249f, 0.08f, 0.012f, 0.003f, 1f);
                    b.glow(0f, 0.26f, 0.27f, 0.22f, 1f, 0.45f);
                    // Ear bolts and antenna.
                    Ink.dark(b);
                    b.cylinder(-0.3f, 0.21f, 0f, 0.06f, 0.06f, 0.08f, 8, true, 0.3f, 0.3f);
                    b.cylinder(0.3f, 0.21f, 0f, 0.06f, 0.06f, 0.08f, 8, true, 0.3f, 0.3f);
                    b.cylinder(0f, 0.48f, 0f, 0.012f, 0.012f, 0.16f, 6, false, 0.3f, 0.3f);
                    Ink.s(b);
                    b.sphere(0f, 0.66f, 0f, 0.035f, 4, 8, 1f);
                    b.glow(0f, 0.66f, 0f, 0.1f + 0.04f * (float) Math.sin(t * 5f), 1f, 1f);
                })
                .part(Part.BODY, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, -0.34f, 0f, 0.27f, 0.34f, 0.15f, 0.5f);
                    // Chest panel with status lights.
                    Ink.dark(b);
                    b.box(0f, -0.25f, 0.153f, 0.16f, 0.13f, 0.005f, 0.3f);
                    for (int i = 0; i < 3; i++) {
                        boolean on = ((int) (t * 3f) + i) % 3 != 0;
                        if (on) {
                            Ink.s(b);
                        } else {
                            Ink.dark(b);
                        }
                        b.box(-0.08f + i * 0.08f, -0.2f, 0.16f, 0.025f, 0.025f, 0.004f, 1f);
                    }
                    Ink.dark(b);
                    b.box(0f, -0.71f, 0f, 0.2f, 0.04f, 0.12f, 0.3f);
                })
                .part(Part.RIGHT_ARM, (b, t) -> roboArm(b, -1f))
                .part(Part.LEFT_ARM, (b, t) -> roboArm(b, 1f))
                .part(Part.RIGHT_LEG, (b, t) -> roboLeg(b))
                .part(Part.LEFT_LEG, (b, t) -> roboLeg(b));
    }

    private static void roboArm(Brush b, float side) {
        float cx = 0.07f * side;
        Ink.p(b);
        b.sphere(cx, 0.02f, 0f, 0.1f, 5, 8, 0.5f);
        Ink.dark(b);
        b.cylinder(cx, -0.42f, 0f, 0.05f, 0.05f, 0.42f, 8, false, 0.3f, 0.3f);
        Ink.p(b);
        b.box(cx, -0.55f, 0f, 0.09f, 0.08f, 0.09f, 0.5f);
        Ink.s(b);
        b.box(cx, -0.2f, 0.06f, 0.02f, 0.06f, 0.004f, 1f);
    }

    private static void roboLeg(Brush b) {
        Ink.dark(b);
        b.cylinder(0f, -0.62f, 0f, 0.055f, 0.055f, 0.6f, 8, false, 0.3f, 0.3f);
        Ink.p(b);
        b.box(0f, -0.3f, 0f, 0.09f, 0.06f, 0.09f, 0.5f);
        b.box(0f, -0.7f, 0.04f, 0.12f, 0.05f, 0.17f, 0.5f);
    }

    // ------------------------------------------------------------------ Shadow Wraith

    /** A hovering hooded wraith with a tattered robe and glowing eyes. */
    private static CharacterModel shadowWraith() {
        Style st = style(Material.SOLID, 0xFF1A1622, 0xFF0B0910, 0xFF9DFFDA);
        st.glow = 0.8f;
        st.opacity = 0.92f;
        return new BuiltinCharacter("shadow_wraith", "Shadow Wraith", "Hooded wraith in a tattered robe", st)
                .part(Part.HEAD, (b, t) -> {
                    // Hood: a box frame open at the front, with a pointed tip.
                    Ink.p(b);
                    b.box(0f, 0.52f, -0.02f, 0.29f, 0.03f, 0.29f, 0.5f);
                    b.box(0f, 0.26f, -0.3f, 0.29f, 0.29f, 0.02f, 0.5f);
                    b.box(-0.29f, 0.26f, -0.02f, 0.02f, 0.29f, 0.29f, 0.5f);
                    b.box(0.29f, 0.26f, -0.02f, 0.02f, 0.29f, 0.29f, 0.5f);
                    b.push();
                    b.translate(0f, 0.53f, -0.15f).rotX(-0.6f);
                    b.cone(0f, 0f, 0f, 0.14f, 0.28f, 8, 0f, 1f);
                    b.pop();
                    // Void face and eyes.
                    Ink.s(b);
                    b.box(0f, 0.25f, 0.05f, 0.25f, 0.25f, 0.2f, 0f);
                    Ink.a(b);
                    float flicker = 0.85f + 0.15f * (float) Math.sin(t * 9f);
                    b.box(-0.09f, 0.28f, 0.255f, 0.035f, 0.02f, 0.004f, 1f);
                    b.box(0.09f, 0.28f, 0.255f, 0.035f, 0.02f, 0.004f, 1f);
                    b.glow(-0.09f, 0.28f, 0.27f, 0.1f * flicker, 1f, 1f);
                    b.glow(0.09f, 0.28f, 0.27f, 0.1f * flicker, 1f, 1f);
                })
                .part(Part.BODY, (b, t) -> {
                    Ink.p(b);
                    b.box(0f, -0.35f, 0f, 0.27f, 0.35f, 0.15f, 0.5f);
                    // Robe flaring out and down over the legs, with ragged strips.
                    b.cylinder(0f, -1.45f, 0f, 0.42f, 0.27f, 0.8f, 10, false, 0.3f, 0.6f);
                    for (int i = 0; i < 10; i++) {
                        float a = (float) (i / 10.0 * Math.PI * 2);
                        float sway = 0.05f * (float) Math.sin(t * 2.2f + i * 1.7f);
                        float len = 0.12f + 0.1f * Kit.rand(i + 7);
                        b.push();
                        b.translate((float) Math.cos(a) * 0.4f, -1.45f, (float) Math.sin(a) * 0.4f).rotY(-a)
                                .rotZ(sway);
                        b.quad(0f, 0f, -0.06f, 0f, 0f, 0.06f, 0f, -len, 0.02f, 0f, -len, -0.02f, 0.3f, 0.3f, 0f, 0f);
                        b.pop();
                    }
                    // Drifting motes.
                    Ink.a(b);
                    for (int i = 0; i < 5; i++) {
                        float ph = Kit.fract(t * 0.3f + Kit.rand(i + 90));
                        float a = Kit.rand(i + 70) * 6.283f + t * 0.4f;
                        b.glow((float) Math.cos(a) * 0.45f, -1.4f + ph * 1.2f, (float) Math.sin(a) * 0.45f,
                                0.05f * (1f - ph), 1f, 0.8f);
                    }
                })
                .part(Part.RIGHT_ARM, (b, t) -> wraithArm(b, -1f))
                .part(Part.LEFT_ARM, (b, t) -> wraithArm(b, 1f));
    }

    private static void wraithArm(Brush b, float side) {
        float cx = 0.06f * side;
        Ink.p(b);
        // Wide sleeve narrowing into a thin forearm with claws.
        b.cylinder(cx, -0.38f, 0f, 0.16f, 0.12f, 0.45f, 8, false, 0.3f, 0.5f);
        Ink.s(b);
        b.box(cx, -0.48f, 0f, 0.04f, 0.1f, 0.04f, 0.2f);
        Ink.a(b);
        for (int i = -1; i <= 1; i++) {
            b.push();
            b.translate(cx + i * 0.025f, -0.58f, 0.02f).rotX((float) Math.PI);
            b.cone(0f, 0f, 0f, 0.012f, 0.08f, 4, 0.6f, 1f);
            b.pop();
        }
    }
}
