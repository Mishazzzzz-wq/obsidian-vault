package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

/**
 * Original voxel designs drawn in place of a held trident (see {@link Weapons} for the conventions).
 * A trident is held around the middle of its shaft, so the model runs from y -32 to about 28, close
 * to the vanilla length.
 */
final class Tridents {
    private static final float V = Weapons.V;

    private Tridents() {
    }

    static void register(List<Cosmetic> out) {
        VoxelArt tide = tideTrident();
        tide.flow = 0.05f;
        out.add(new Cosmetic("trident_tide", "Tide Trident", Slot.TRIDENTS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF1C8C9A, 0xFF35D6C0, 0xFFE4FFF2), (b, p) -> {
            tide.draw(b, p.light, b.style().opacity);
            Weapons.glow(b, 0f, 9.5f, 0.3f, 0xFFBFFFF2, 0.7f + 0.2f * Kit.wave(b.time() * 2f));
            for (int i = 0; i < 3; i++) {
                float t = Kit.fract(b.time() * 0.3f + i / 3f);
                Weapons.glow(b, (i - 1) * 4f, 12f + t * 16f, 0.1f, 0xFFE4FFF2, 0.7f * (1f - t));
            }
        }));
        VoxelArt storm = stormFork();
        out.add(new Cosmetic("trident_storm", "Storm Fork", Slot.TRIDENTS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF7A4BFF, 0xFF5FC8FF, 0xFFFFFFFF), (b, p) -> {
            storm.draw(b, p.light, b.style().opacity);
            // The prongs flicker like a charge jumping between them.
            for (int i = 0; i < 3; i++) {
                float f = Kit.rand((int) (b.time() * 12f) * 3 + i);
                b.glow((i - 1) * 6.5f * V, (i == 1 ? 24f : 19f) * V, 0f, 0.34f, 0.6f, 0.3f + 0.5f * f);
            }
            Weapons.glow(b, 0f, 8f, 0.24f, 0xFF9FD8FF, 0.8f);
        }));
        VoxelArt hell = infernalTrident();
        hell.flow = 0.07f;
        out.add(new Cosmetic("trident_infernal", "Infernal Trident", Slot.TRIDENTS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF7A1020, 0xFFE8302A, 0xFFFFC24A), (b, p) -> {
            hell.draw(b, p.light, b.style().opacity);
            Weapons.glow(b, 0f, 8f, 0.3f, 0xFFFF7A1A, 0.8f + 0.2f * Kit.wave(b.time() * 4f));
            for (int i = 0; i < 3; i++) {
                b.glow((i - 1) * 6f * V, (i == 1 ? 26f : 21f) * V, 0f, 0.24f, 0.95f, 0.45f + 0.3f * Kit.wave(b.time() * 5f + i * 2f));
            }
        }));
    }

    /** A shaft from the butt to {@code top} with bands, a wrapped grip and a pointed end. */
    private static void shaft(float x, float y, float top, int lit, int dark, int metal, VoxelArt.Cell c) {
        float ax = Math.abs(x);
        if (y < -28f) {
            // Pointed butt.
            if (ax < 1.9f - (-28f - y) * 0.42f) {
                c.fixed(x < 0 ? metal : VoxelArt.scale(metal, 0.78f), 2);
            }
            return;
        }
        if (y >= top) {
            return;
        }
        boolean band = (y < -27f) || (y >= -6f && y < -5f) || (y >= 5f && y < 6f) || (y >= -17f && y < -16f);
        if (band) {
            if (ax < 2f) {
                c.fixed(x < 0 ? metal : VoxelArt.scale(metal, 0.8f), 3);
            }
            return;
        }
        if (ax < 1f) {
            boolean wrap = y >= -5f && y < 5f && Math.floorMod((int) Math.floor(y + x), 3) == 0;
            c.fixed(VoxelArt.scale(x < 0 ? lit : dark, wrap ? 1.4f : 1f), 2);
        }
    }

    // ------------------------------------------------------------ Tide Trident

    /** Wave-shaped outer prongs around a tall leaf blade, with a pearl in a gold socket. */
    private static VoxelArt tideTrident() {
        float[] right = {0f, 9.5f, 4.5f, 10f, 7.2f, 13f, 7f, 17f, 6f, 20f, 7.4f, 24f};
        float[] left = Weapons.mirror(right);
        float[] curl = {3f, 9f, 5.5f, 6.5f, 4f, 4.5f};
        float[] curlL = Weapons.mirror(curl);
        float[] t = new float[1];
        return new VoxelArt(V, -11, -33, 11, 30, (x, y, c) -> {
            float ax = Math.abs(x);
            float gy = y - 9.5f;
            float g = (float) Math.sqrt(x * x + gy * gy);
            if (g < 1.7f) {
                c.fixed(x < 0 && gy > 0 ? 0xFFFFFFFF : 0xFFD5F5EE, 4);
                c.glowing();
                return;
            }
            if (g < 2.8f) {
                c.fixed(x - gy < 0 ? 0xFFF2CF6B : 0xFFC99A3A, 3);
                return;
            }
            // Middle blade: a slim leaf.
            if (y >= 11f && y < 29f) {
                float k = (y - 11f) / 18f;
                float hw = 0.9f + 1.9f * (float) Math.sin(Math.min(1f, k * 1.05f) * Math.PI * 0.95f + 0.1f) * (1f - 0.3f * k);
                hw = Math.min(hw, (29.5f - y) * 0.5f);
                if (ax < hw) {
                    c.style(0.2f + 0.8f * k, ax < 0.6f ? -0.2f : hw - ax < 1f ? 0.25f : 0f, 2);
                    return;
                }
            }
            if (VoxelArt.stroke(x, y, x < 0 ? left : right, 1.6f, 0.4f, t)) {
                c.style(t[0], t[0] > 0.85f ? 0.3f : 0f, 2);
                if (t[0] > 0.8f) {
                    c.glowing();
                }
                return;
            }
            if (VoxelArt.stroke(x, y, x < 0 ? curlL : curl, 0.9f, 0.5f, t)) {
                c.fixed(t[0] > 0.6f ? 0xFFF2CF6B : 0xFFC99A3A, 2);
                return;
            }
            shaft(x, y, 8f, 0xFF1F5F73, 0xFF174A5C, 0xFFE0B550, c);
        });
    }

    // ------------------------------------------------------------ Storm Fork

    /** Three jagged lightning bolts on a dark steel shaft. */
    private static VoxelArt stormFork() {
        float[] mid = {0f, 9f, 1.8f, 14f, -1.6f, 17.5f, 1.4f, 22f, 0f, 29f};
        float[] right = {1f, 9f, 6f, 11f, 5f, 14.5f, 8f, 17f, 6.6f, 24.5f};
        float[] left = Weapons.mirror(right);
        float[] t = new float[1];
        return new VoxelArt(V, -11, -33, 11, 30, (x, y, c) -> {
            float ax = Math.abs(x);
            if (ax + Math.abs(y - 8f) < 2.2f) {
                c.fixed(0xFFDDF4FF, 4);
                c.glowing();
                return;
            }
            if (ax < 3.4f && y >= 5.5f && y < 10.5f && ax + Math.abs(y - 8f) < 4.6f) {
                c.fixed(x < 0 ? 0xFF6F7896 : 0xFF535B78, 3);
                return;
            }
            boolean hit = VoxelArt.stroke(x, y, mid, 1.7f, 0.3f, t);
            if (!hit) {
                hit = VoxelArt.stroke(x, y, x < 0 ? left : right, 1.5f, 0.3f, t);
            }
            if (hit) {
                c.style(t[0], 0.1f, 2);
                c.glowing();
                return;
            }
            shaft(x, y, 6f, 0xFF3A4060, 0xFF2B304A, 0xFF8E9AC0, c);
        });
    }

    // ------------------------------------------------------------ Infernal Trident

    /** Horned, barbed prongs with hot tips on a charred shaft with an ember socket. */
    private static VoxelArt infernalTrident() {
        float[] right = {0f, 8f, 5f, 8.5f, 8.6f, 12f, 8.6f, 17f, 6f, 22.5f};
        float[] left = Weapons.mirror(right);
        float[] horn = {2.5f, 7f, 6.5f, 5f, 8.5f, 1.5f};
        float[] hornL = Weapons.mirror(horn);
        float[] t = new float[1];
        return new VoxelArt(V, -12, -33, 12, 31, (x, y, c) -> {
            float ax = Math.abs(x);
            float gy = y - 8f;
            float g = (float) Math.sqrt(x * x + gy * gy);
            if (g < 1.6f) {
                c.fixed(0xFFFFC24A, 4);
                c.glowing();
                return;
            }
            if (g < 3f) {
                c.fixed(x - gy < 0 ? 0xFF4A3A44 : 0xFF35282F, 3);
                return;
            }
            // Middle prong with a barbed, arrow-shaped point.
            if (y >= 10f && y < 30f) {
                float hw = y < 21f ? 1.4f : (30f - y) * 0.42f;
                if (ax < hw) {
                    float k = (y - 10f) / 20f;
                    c.style(k, ax < 0.6f && k < 0.8f ? -0.2f : 0f, 2);
                    if (k > 0.75f) {
                        c.glowing();
                    }
                    return;
                }
            }
            if (VoxelArt.stroke(x, y, x < 0 ? left : right, 1.8f, 0.3f, t)) {
                c.style(t[0], 0f, 2);
                if (t[0] > 0.75f) {
                    c.glowing();
                }
                return;
            }
            if (VoxelArt.stroke(x, y, x < 0 ? hornL : horn, 1.2f, 0.3f, t)) {
                c.fixed(t[0] > 0.6f ? 0xFFE9D9C4 : 0xFF9A8478, 2);
                return;
            }
            shaft(x, y, 6f, 0xFF3B2A30, 0xFF2A1D22, 0xFF8E3A2A, c);
        });
    }
}
