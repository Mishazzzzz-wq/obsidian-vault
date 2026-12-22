package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Slot;

import java.util.List;

/**
 * Original voxel designs drawn in place of a held mace (see {@link Weapons} for the conventions).
 * Heads are deep, not flat like blades: a cell's depth step is 0.75 voxels to each side.
 */
final class Maces {
    private static final float V = Weapons.V;
    private static final float DEPTH_STEP = 0.75f;

    private Maces() {
    }

    static void register(List<Cosmetic> out) {
        VoxelArt meteor = meteorMace();
        meteor.flow = 0.08f;
        out.add(new Cosmetic("mace_meteor", "Meteor Mace", Slot.MACES, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFFFFE45C, 0xFFFF7A1A, 0xFFD6202A), (b, p) -> {
            meteor.draw(b, p.light, b.style().opacity);
            b.glow(0f, 25f * V, 0f, 0.75f, 0.5f, 0.35f + 0.12f * Kit.wave(b.time() * 2.2f));
            for (int i = 0; i < 5; i++) {
                float t = Kit.fract(b.time() * 0.35f + i * 0.2f);
                float x = (Kit.rand(i * 31 + 7) - 0.5f) * 16f;
                Weapons.glow(b, x, 27f + t * 14f, 0.12f, 0xFFFF9A2A, 0.8f * (1f - t));
            }
        }));
        VoxelArt star = morningstar();
        out.add(new Cosmetic("mace_morningstar", "Star Mace", Slot.MACES, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF6A4BE0, 0xFFB48CFF, 0xFFFFF1CF), (b, p) -> {
            star.draw(b, p.light, b.style().opacity);
            b.glow(0f, 25f * V, 0f, 0.42f, 1f, 0.7f + 0.2f * Kit.wave(b.time() * 3f));
            for (int i = 0; i < 8; i++) {
                float a = (float) (i * Math.PI / 4);
                float r = (i & 1) == 0 ? 13f : 10f;
                Weapons.glow(b, r * (float) Math.cos(a), 25f + r * (float) Math.sin(a), 0.14f, 0xFFFFF1CF,
                        0.45f + 0.3f * Kit.wave(b.time() * 2.6f + i * 1.9f));
            }
        }));
        VoxelArt glacier = glacierMaul();
        out.add(new Cosmetic("mace_glacier", "Glacier Maul", Slot.MACES, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF4F7BE8, 0xFF8FD0FF, 0xFFE9FCFF), (b, p) -> {
            glacier.draw(b, p.light, b.style().opacity);
            Weapons.glow(b, -11f, 25f, 0.3f, 0xFFBDF4FF, 0.4f + 0.15f * Kit.wave(b.time() * 1.8f));
            Weapons.glow(b, 11f, 25f, 0.3f, 0xFFBDF4FF, 0.4f + 0.15f * Kit.wave(b.time() * 1.8f + 2f));
            Weapons.glow(b, 0f, -7f, 0.16f, 0xFF9EE8FF, 0.6f);
        }));
    }

    /** Depth steps of a ball at distance d from its center. */
    private static int ball(float r, float d) {
        return Math.max(1, Math.round((float) Math.sqrt(Math.max(0f, r * r - d * d)) / DEPTH_STEP));
    }

    // ------------------------------------------------------------ Meteor Mace

    /** A round lump of dark rock split by glowing cracks, on an iron-banded haft. */
    private static VoxelArt meteorMace() {
        // Centers of the rock's plates; the cracks run where two of them are equally near.
        float[] plates = {-6f, 30f, 0.5f, 32f, 6.5f, 29f, -7.5f, 23f, -1f, 25.5f, 5.5f, 22.5f, -3.5f, 18.5f, 2.5f, 17.5f};
        return new VoxelArt(V, -11, -9, 11, 36, (x, y, c) -> {
            float ax = Math.abs(x);
            float dy = y - 25f;
            float d = (float) Math.sqrt(x * x + dy * dy);
            // A slightly lumpy outline.
            float ang = (float) Math.atan2(dy, x);
            float r = 8.2f + 0.6f * (float) Math.sin(ang * 5f + 0.6f) + 0.4f * (float) Math.sin(ang * 9f);
            if (d < r) {
                float near = Float.MAX_VALUE;
                float next = Float.MAX_VALUE;
                int plate = 0;
                for (int i = 0; i < plates.length; i += 2) {
                    float q = (float) Math.hypot(x - plates[i], y - plates[i + 1]);
                    if (q < near) {
                        next = near;
                        near = q;
                        plate = i / 2;
                    } else if (q < next) {
                        next = q;
                    }
                }
                int depth = ball(8.2f, d);
                if (next - near < 1.3f) {
                    c.style(d / 10f, 0f, Math.max(1, depth - 1));
                    c.glowing();
                    return;
                }
                boolean lit = x - dy < 0f;
                int h = VoxelArt.hash((int) Math.floor(x), (int) Math.floor(y));
                int rock = plate % 3 == 0 ? 0xFF4A3F4C : plate % 3 == 1 ? 0xFF3C333F : 0xFF544752;
                c.fixed(VoxelArt.scale(rock, (lit ? 1.15f : 0.85f) + (h % 5 == 0 ? 0.12f : 0f)), depth);
                return;
            }
            // Iron collar under the head.
            if (ax < 3f && y >= 13.5f && y < 17f) {
                c.fixed(y > 16f ? 0xFF8A8494 : x < 0 ? 0xFF6B6675 : 0xFF565160, 4);
                return;
            }
            haft(x, y, 14f, 0xFF5B2A20, 0xFF47201A, 0xFF8A8494, c);
        });
    }

    /** A wrapped haft up to {@code top} with metal bands, and a round pommel. */
    private static void haft(float x, float y, float top, int lit, int dark, int metal, VoxelArt.Cell c) {
        float ax = Math.abs(x);
        float py = y + 6f;
        if (x * x + py * py < 5.5f) {
            c.fixed(x < 0 && py > -0.5f ? metal : VoxelArt.scale(metal, 0.75f), 3);
            return;
        }
        if (y < -4f || y >= top) {
            return;
        }
        if (ax < 2f && (y < -3f || (y >= 4f && y < 5f))) {
            c.fixed(x < 0 ? metal : VoxelArt.scale(metal, 0.8f), 3);
            return;
        }
        if (ax < 1f) {
            boolean wrap = y < 4f && Math.floorMod((int) Math.floor(y + x), 3) == 0;
            c.fixed(VoxelArt.scale(x < 0 ? lit : dark, wrap ? 1.35f : 1f), 2);
        }
    }

    // ------------------------------------------------------------ Star Mace

    /** A steel ball with eight long spikes around a glowing heart. */
    private static VoxelArt morningstar() {
        float[][] spikes = new float[8][];
        for (int i = 0; i < 8; i++) {
            float a = (float) (i * Math.PI / 4);
            float r = (i & 1) == 0 ? 13.5f : 10.5f;
            spikes[i] = new float[]{0f, 25f, r * (float) Math.cos(a), 25f + r * (float) Math.sin(a)};
        }
        float[] t = new float[1];
        return new VoxelArt(V, -14, -9, 14, 39, (x, y, c) -> {
            float dy = y - 25f;
            float d = (float) Math.sqrt(x * x + dy * dy);
            if (d < 2.6f) {
                c.style(1f, d < 1.4f ? 0.5f : 0f, 7);
                c.glowing();
                return;
            }
            if (d < 6.5f) {
                int depth = Math.min(6, ball(6.5f, d));
                if (d < 3.6f) {
                    c.fixed(0xFF2B2740, 7);
                    return;
                }
                boolean seam = Math.abs(Math.abs(x) - Math.abs(dy)) < 0.9f;
                c.fixed(seam ? 0xFF4A4568 : x - dy < 0f ? 0xFFA9A6C4 : 0xFF7D799C, depth);
                return;
            }
            for (float[] s : spikes) {
                if (VoxelArt.stroke(x, y, s, 2.6f, 0.3f, t)) {
                    c.style(Math.max(0f, (t[0] - 0.45f) / 0.55f), 0f, t[0] < 0.7f ? 3 : 2);
                    if (t[0] > 0.8f) {
                        c.glowing();
                    }
                    return;
                }
            }
            if (Math.abs(x) < 2f && y >= 12f && y < 14f) {
                c.fixed(x < 0 ? 0xFFE7D9A6 : 0xFFC4B277, 3);
                return;
            }
            haft(x, y, 19f, 0xFF3B3560, 0xFF2D284C, 0xFFD9CB95, c);
        });
    }

    // ------------------------------------------------------------ Glacier Maul

    /** A heavy double-faced hammer head cut from ice, held by a steel frame. */
    private static VoxelArt glacierMaul() {
        return new VoxelArt(V, -14, -9, 14, 37, (x, y, c) -> {
            float ax = Math.abs(x);
            float ady = Math.abs(y - 25f);
            // Steel frame around the middle, with a cap on top.
            if (ax < 3f && ady < 8f) {
                boolean rivet = Math.abs(ax - 1.5f) < 0.6f && Math.abs(ady - 5.5f) < 0.6f;
                if (ax + ady < 2.6f) {
                    c.style(1f, 0.2f, 7);
                    c.glowing();
                } else {
                    c.fixed(rivet ? 0xFFDDE6F2 : x < 0 ? 0xFF5E6E94 : 0xFF4A5878, 6);
                }
                return;
            }
            if (y >= 33f && ax < 3f - (y - 33f) * 0.8f) {
                c.fixed(x < 0 ? 0xFFDDE6F2 : 0xFFA9B6CC, 4);
                return;
            }
            // Ice blocks flaring toward both faces, with cut corners.
            float half = 5.2f + ax * 0.16f;
            if (ax < 13f && ady < half && ax + ady < 18.2f) {
                float u = Math.max(0f, Math.min(1f, 0.2f + 0.05f * ax + 0.35f * facet(x, y)));
                boolean rim = ax >= 12f || half - ady < 1f;
                c.style(u, rim ? 0.35f : 0f, rim ? 4 : 5);
                if (rim) {
                    c.glowing();
                }
                return;
            }
            haft(x, y, 18f, 0xFF35508F, 0xFF2A3F74, 0xFFA9B6CC, c);
        });
    }

    /** 0..1 per slanted patch, for cut ice. */
    private static float facet(float x, float y) {
        int i = Math.floorDiv((int) Math.floor(x + y), 5);
        int j = Math.floorDiv((int) Math.floor(x - y), 5);
        return (VoxelArt.hash(i, j) % 1000) / 1000f;
    }
}
