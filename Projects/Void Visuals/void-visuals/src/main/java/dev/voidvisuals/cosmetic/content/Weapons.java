package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Anchor;
import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Pose;
import dev.voidvisuals.cosmetic.Slot;
import dev.voidvisuals.util.ColorUtil;

import java.util.List;

/**
 * Weapons: original voxel designs drawn in place of a held sword, and the axes also of a held axe (see
 * {@link dev.voidvisuals.cosmetic.WeaponRenderer}). The blade (or axe head) takes the style's
 * gradient, so it can be recolored; handles, guards and gems keep fixed colors.
 */
final class Weapons {
    /** One voxel, in blocks (a vanilla item pixel is 1/16). */
    static final float V = 1f / 30f;
    private static final float TAU = (float) (Math.PI * 2);

    private Weapons() {
    }

    static void register(List<Cosmetic> out) {
        VoxelArt ember = emberGreatsword();
        ember.flow = 0.05f;
        out.add(new Cosmetic("weapon_ember_sword", "Ember Greatsword", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF6A2BE0, 0xFFFF3B3B, 0xFFFFE45C), (b, p) -> {
            ember.draw(b, p.light, b.style().opacity);
            glow(b, 0f, 4.5f, 0.32f, 0xFFFF9A2A, 0.9f);
            glow(b, 0f, -5.5f, 0.2f, 0xFFE040C8, 0.8f);
            for (int i = 0; i < 4; i++) {
                float y = 12f + i * 8f;
                b.glow(0f, y * V, 0f, 0.34f, (y - 6f) / 36f, 0.55f + 0.25f * Kit.wave(b.time() * 4f + i * 1.7f));
            }
        }));
        VoxelArt dawn = dawnAxe();
        out.add(new Cosmetic("weapon_dawn_axe", "Dawn Axe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFFE09A2E, 0xFFF6D9A6, 0xFFF4FF9C), (b, p) -> {
            dawn.draw(b, p.light, b.style().opacity);
            glow(b, -9.2f, 30f, 0.26f, 0xFFFFF1CF, 0.9f);
            for (int i = 0; i < 5; i++) {
                float a = (float) Math.toRadians(140 + i * 20);
                float x = 2f + 15.2f * (float) Math.cos(a);
                float y = 30f + 15.2f * (float) Math.sin(a);
                glow(b, x, y, 0.22f, 0xFFF4FF9C, 0.5f + 0.3f * Kit.wave(b.time() * 2.5f + i));
            }
        }));
        VoxelArt nebula = nebulaPickaxe();
        out.add(new Cosmetic("weapon_nebula_pickaxe", "Nebula Pickaxe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFFFF5FD8, 0xFF8A4BFF, 0xFFFFE3C4), (b, p) -> {
            nebula.draw(b, p.light, b.style().opacity);
            glow(b, 0f, 26f, 0.3f, 0xFF3DE8C0, 0.8f + 0.2f * Kit.wave(b.time() * 3f));
            glow(b, -15.5f, 18.5f, 0.16f, 0xFFFFE3C4, 0.6f);
            glow(b, 15.5f, 18.5f, 0.16f, 0xFFFFE3C4, 0.6f);
            glow(b, 0f, -8f, 0.16f, 0xFF4FC3F7, 0.6f);
        }));
        VoxelArt inferno = infernoAxe();
        inferno.flow = 0.07f;
        out.add(new Cosmetic("weapon_inferno_axe", "Inferno Axe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF8B1340, 0xFFFF2D6A, 0xFFFFE24A), (b, p) -> {
            inferno.draw(b, p.light, b.style().opacity);
            for (int i = 0; i < 6; i++) {
                float a = (float) Math.toRadians(130 + i * 20);
                float x = -3f + 12f * (float) Math.cos(a);
                float y = 27f + 12f * (float) Math.sin(a);
                glow(b, x, y, 0.24f, 0xFFFF9A2A, 0.45f + 0.35f * Kit.wave(b.time() * 5f + i * 2.1f));
            }
        }));
        VoxelArt cinder = cinderScythe();
        cinder.flow = 0.04f;
        out.add(new Cosmetic("weapon_cinder_scythe", "Cinder Scythe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFFFF7A1A, 0xFFE8203A, 0xFF9A2BB8), (b, p) -> {
            cinder.draw(b, p.light, b.style().opacity);
            for (int i = 0; i < 5; i++) {
                float[] at = CINDER_GLOWS[i];
                glow(b, cinder.size, at[0], at[1], 0.3f, 0xFFFF5A2A, 0.45f + 0.3f * Kit.wave(b.time() * 4f + i * 1.9f));
            }
            glow(b, cinder.size, 3f, 45.5f, 0.18f, 0xFFFF8A2A, 0.7f);
            glow(b, cinder.size, 0f, -9f, 0.2f, 0xFFD6F2EC, 0.6f);
        }));
        VoxelArt frost = frostScythe();
        out.add(new Cosmetic("weapon_frost_scythe", "Frost Scythe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFFBDF4FF, 0xFF8FB6FF, 0xFF5B6CF0), (b, p) -> {
            frost.draw(b, p.light, b.style().opacity);
            glow(b, frost.size, 0.2f, 36.5f, 0.24f, 0xFFB8C4FF, 0.8f);
            for (int i = 0; i < 5; i++) {
                float[] at = FROST_GLOWS[i];
                glow(b, frost.size, at[0], at[1], 0.3f, 0xFFBDF4FF, 0.4f + 0.25f * Kit.wave(b.time() * 2f + i * 1.3f));
            }
            glow(b, frost.size, 0.2f, -13f, 0.18f, 0xFF9EE8FF, 0.7f);
        }));
        VoxelArt sunsteel = sunsteelAxe();
        out.add(new Cosmetic("weapon_sunsteel_axe", "Sunsteel Axe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFFB83A2E, 0xFFF08A3C, 0xFFFFF2A8), (b, p) -> {
            sunsteel.draw(b, p.light, b.style().opacity);
            glow(b, sunsteel.size, 0f, 26.5f, 0.24f, 0xFFFF9A3A, 0.85f);
            glow(b, sunsteel.size, 2.2f, -10f, 0.16f, 0xFFE0443A, 0.7f);
            for (int i = 0; i < 4; i++) {
                float y = 9f + i * 6.5f;
                float x = -17f + 0.02f * (y - 20f) * (y - 20f);
                glow(b, sunsteel.size, x + 0.5f, y, 0.26f, 0xFFFFF2A8, 0.45f + 0.25f * Kit.wave(b.time() * 2.4f + i));
            }
        }));
        VoxelArt sickle = abyssSickle();
        out.add(new Cosmetic("weapon_abyss_sickle", "Abyss Sickle", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF1B2550, 0xFF2E5C8A, 0xFF7FE6FF), (b, p) -> {
            sickle.draw(b, p.light, b.style().opacity);
            for (int i = 0; i < 4; i++) {
                float[] at = SICKLE_GLOWS[i];
                glow(b, sickle.size, at[0], at[1], 0.2f, 0xFFBFF6FF, 0.5f + 0.3f * Kit.wave(b.time() * 3f + i * 1.6f));
            }
        }));
        VoxelArt twin = twinbladeAxe();
        out.add(new Cosmetic("weapon_twinblade_axe", "Twinblade Axe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF838DA2, 0xFFAEB8CA, 0xFFCFE6FF), (b, p) -> {
            twin.draw(b, p.light, b.style().opacity);
            for (int i = 0; i < 4; i++) {
                float[] at = TWIN_GLOWS[i];
                glow(b, at[0], at[1], 0.26f, 0xFFCFE6FF, 0.35f + 0.2f * Kit.wave(b.time() * 2f + i * 1.5f));
            }
        }));
        VoxelArt harvest = harvestScythe();
        out.add(new Cosmetic("weapon_harvest_scythe", "Harvest Scythe", Slot.WEAPONS, Anchor.HAND,
                Kit.style(Material.GRADIENT, 0xFF8F98A8, 0xFFB8C2D2, 0xFFD8ECFF), (b, p) -> {
            harvest.draw(b, p.light, b.style().opacity);
            for (int i = 0; i < 4; i++) {
                float[] at = HARVEST_GLOWS[i];
                glow(b, harvest.size, at[0], at[1], 0.24f, 0xFFD8ECFF, 0.3f + 0.2f * Kit.wave(b.time() * 1.8f + i * 1.4f));
            }
        }));
        // The axe designs can also be worn on axes, with their own style there.
        for (Cosmetic c : List.copyOf(out)) {
            if (c.slot() == Slot.WEAPONS && c.id().endsWith("_axe")) {
                String design = c.id().substring("weapon_".length(), c.id().length() - "_axe".length());
                out.add(new Cosmetic("axe_" + design, c.name(), Slot.AXES, c.anchor(), c.defaults(), c::draw));
            }
        }
    }

    private static final float[][] HARVEST_GLOWS = {{-8f, 37.5f}, {-14f, 32f}, {-18.6f, 25f}, {-21.4f, 17.5f}};
    private static final float[][] TWIN_GLOWS = {{-12.4f, 23f}, {-12.6f, 33f}, {12.4f, 23f}, {12.6f, 33f}};
    private static final float[][] CINDER_GLOWS = {{-8f, 37.5f}, {-15f, 31f}, {-17f, 23f}, {-17f, 15f}, {-15.5f, 8f}};
    private static final float[][] FROST_GLOWS = {{-8f, 35f}, {-14.5f, 30f}, {-16.5f, 22f}, {-16.2f, 14f}, {-14.5f, 7.5f}};
    private static final float[][] SICKLE_GLOWS = {{-5f, 16.5f}, {-8.5f, 14.5f}, {-9.3f, 10f}, {-8.6f, 6f}};

    /** A glow sprite with a fixed color at a point given in voxels. */
    static void glow(Brush b, float x, float y, float size, int color, float strength) {
        glow(b, V, x, y, size, color, strength);
    }

    static void glow(Brush b, float voxel, float x, float y, float size, int color, float strength) {
        b.glowColor(x * voxel, y * voxel, 0f, size, color, strength);
    }

    /** Stable 0..1 noise in square patches, for mottled blades. */
    private static float patch(float x, float y, int size) {
        return (VoxelArt.hash(Math.floorDiv((int) Math.floor(x), size), Math.floorDiv((int) Math.floor(y), size)) % 1000) / 1000f;
    }

    // ------------------------------------------------------------ Ember Greatsword

    /** A flame-edged greatsword: horned navy guard, glowing ember gem, crystal pommel. */
    private static VoxelArt emberGreatsword() {
        float[] hornR = {6.5f, 4.6f, 9f, 6.5f, 10.2f, 9.2f, 9.6f, 11.4f, 8f, 12f};
        float[] hornL = mirror(hornR);
        float[] t = new float[1];
        return new VoxelArt(V, -12, -9, 12, 44, (x, y, c) -> {
            float ax = Math.abs(x);
            // Pommel: an indigo crystal with a magenta heart.
            float py = y + 5.5f;
            if (ax / 2.6f + Math.abs(py) / 2.8f <= 1f) {
                if (ax < 1f && Math.abs(py) < 1f) {
                    c.fixed(0xFFE23BC8, 3);
                    c.glowing();
                } else {
                    boolean lit = x < 0 ? py > 0 : py > 1f;
                    c.fixed(lit ? 0xFF5A4BD0 : 0xFF33287A, 2);
                }
                return;
            }
            // Grip: dark wrapped leather.
            if (y >= -3f && y < 3f && ax < 1f) {
                boolean band = (((int) Math.floor(y)) + (x > 0 ? 1 : 0) & 1) == 0;
                c.fixed(band ? 0xFF2A1A38 : 0xFF46305E, 2);
                return;
            }
            // Guard gem, then its rim.
            float gy = y - 4.5f;
            float gr = (float) Math.sqrt(x * x + gy * gy);
            if (gr < 1.7f) {
                c.fixed(gr < 0.9f ? 0xFFFFD27A : 0xFFFF8A1F, 3);
                c.glowing();
                return;
            }
            if (gr < 2.7f) {
                c.fixed(0xFF3A4285, 3);
                return;
            }
            // Crossguard bar with curled horns.
            float bar = 1.6f - ax * 0.06f;
            if (y >= 3f && y < 3f + 2f * bar && ax < 8f) {
                c.fixed(y > 3f + 2f * bar - 1f ? 0xFF4250A0 : 0xFF262B57, 2);
                return;
            }
            if (VoxelArt.stroke(x, y, x > 0 ? hornR : hornL, 1.1f, 0.45f, t)) {
                c.fixed(t[0] > 0.7f ? 0xFF6470C8 : t[0] > 0.35f ? 0xFF3A4285 : 0xFF262B57, 2);
                return;
            }
            // Flame blade.
            if (y >= 6f && y < 43f) {
                float k = (y - 6f) / 37f;
                float center = 0.6f * (float) Math.sin(y * 0.33f) * k;
                float dx = x - center;
                float saw = Kit.fract((y - 6f) / 5.5f + (dx > 0 ? 0.5f : 0f));
                float hw = 3.6f * (1f - (float) Math.pow(k, 2.3)) + 2.1f * saw * saw * (1f - k * 0.6f) - 0.4f;
                if (Math.abs(dx) < hw) {
                    float edge = hw - Math.abs(dx);
                    float mix = edge < 1f ? 0.32f : Math.abs(dx) < 0.6f && k < 0.85f ? -0.22f : 0f;
                    c.style(k, mix, Math.abs(dx) < 1.2f ? 2 : 1);
                    if (edge < 1f || k > 0.8f) {
                        c.glowing();
                    }
                }
            }
        });
    }

    // ------------------------------------------------------------ Dawn Axe

    /** A long-hafted crescent axe: glowing pale edge, sun emblem, horned gold socket. */
    private static VoxelArt dawnAxe() {
        float[] hornL = {-1.4f, 35f, -2.8f, 38.5f, -4.6f, 41.5f};
        float[] hornR = mirror(hornL);
        float[] t = new float[1];
        return new VoxelArt(V, -18, -10, 8, 46, (x, y, c) -> {
            float ax = Math.abs(x);
            // Gold pommel.
            float py = y + 6.5f;
            if (ax / 1.9f + Math.abs(py) / 2.2f <= 1f) {
                c.fixed(x < 0 && py > -0.5f ? 0xFFFFE08A : 0xFFE0AE45, 3);
                return;
            }
            // Horn spikes over the socket.
            if (y >= 35f && VoxelArt.stroke(x, y, x < 0 ? hornL : hornR, 0.95f, 0.3f, t)) {
                c.fixed(t[0] > 0.6f ? 0xFFFFE9B0 : 0xFFE7B54A, 2);
                return;
            }
            // Sun emblem on the blade.
            float ex = x + 9.2f;
            float ey = y - 30f;
            float er = (float) Math.sqrt(ex * ex + ey * ey);
            if (er < 1.3f) {
                c.fixed(0xFFFFF1CF, 3);
                c.glowing();
                return;
            }
            if (er < 2.2f) {
                c.fixed(0xFFD6284F, 3);
                return;
            }
            if (er < 3.3f) {
                float ang = (float) Math.atan2(ey, ex);
                float ray = (float) Math.cos(ang * 8f);
                if (ray > 0f) {
                    int idx = Math.floorMod(Math.round(ang / TAU * 8f), 2);
                    c.fixed(idx == 0 ? 0xFFE23B9A : 0xFF8A2BD0, 3);
                    return;
                }
            }
            // Socket.
            if (ax < 2.2f && y >= 24f && y < 35f) {
                boolean rivet = ax > 0.5f && ax < 1.5f && (Math.abs(y - 26.5f) < 0.6f || Math.abs(y - 32.5f) < 0.6f);
                c.fixed(rivet ? 0xFF8A5A1A : x < 0 ? 0xFFF0C55A : 0xFFD6A03E, 3);
                return;
            }
            // Haft: dark red with purple flecks and gold bands.
            if (ax < 1f && y >= -4.5f && y < 36f) {
                boolean band = (y >= -3f && y < -2f) || (y >= 8f && y < 9.5f) || (y >= 19f && y < 20f);
                if (band) {
                    c.fixed(0xFFE0AE45, 2);
                } else {
                    int h = VoxelArt.hash((int) Math.floor(x), (int) Math.floor(y));
                    c.fixed(h % 6 == 0 ? 0xFF5B2B86 : x < 0 ? 0xFF7E1A36 : 0xFF63122B, 2);
                }
                return;
            }
            // Crescent blade on -X.
            float dax = x - 2f;
            float day = y - 30f;
            float da = (float) Math.sqrt(dax * dax + day * day);
            float dbx = x - 4f;
            float dbx2 = dbx * dbx;
            float db = (float) Math.sqrt(dbx2 + day * day);
            float ra = 15.5f;
            float rb = 9.5f;
            if (x < -1.5f && da < ra && db > rb) {
                float outer = ra - da;
                float inner = db - rb;
                float u = inner / Math.max(0.01f, inner + outer);
                boolean edge = outer < 1.4f;
                c.style(u, edge ? 0.25f : 0f, edge ? 1 : 2);
                if (edge) {
                    c.glowing();
                }
            }
        });
    }

    // ------------------------------------------------------------ Nebula Pickaxe

    /** A crescent pickaxe: pink-violet head, dark core with a teal cross gem, claw pommel. */
    private static VoxelArt nebulaPickaxe() {
        float[] clawL = {-0.6f, -7.5f, -2.8f, -8.6f, -3.6f, -10.2f, -3f, -11.6f};
        float[] clawR = mirror(clawL);
        float[] t = new float[1];
        return new VoxelArt(V, -18, -13, 18, 32, (x, y, c) -> {
            float ax = Math.abs(x);
            // Claw pommel.
            float py = y + 8f;
            if (ax / 1.5f + Math.abs(py) / 2.1f <= 1f) {
                c.fixed(0xFF4FC3F7, 3);
                c.glowing();
                return;
            }
            if (y < -6f && VoxelArt.stroke(x, y, x < 0 ? clawL : clawR, 0.9f, 0.35f, t)) {
                c.fixed(t[0] > 0.7f ? 0xFF8BE4FF : 0xFF2F7FD6, 2);
                return;
            }
            // Core and cross gem.
            float cy = y - 26f;
            if (ax < 4.2f && Math.abs(cy) < 4.2f && ax + Math.abs(cy) < 7.2f) {
                boolean cross = ax < 3.2f && Math.abs(cy) < 3.2f && Math.abs(ax - Math.abs(cy)) < 0.9f;
                if (cross) {
                    c.fixed(ax < 1.2f && Math.abs(cy) < 1.2f ? 0xFFB6FF4A : 0xFF3DE8C0, 4);
                    c.glowing();
                } else {
                    boolean rim = ax > 3.2f || Math.abs(cy) > 3.2f || ax + Math.abs(cy) > 6.2f;
                    c.fixed(rim ? 0xFF41339A : 0xFF2A1F6B, 3);
                }
                return;
            }
            // Head: a tapered arc across the top.
            float hy = y - 8f;
            float r = (float) Math.sqrt(x * x + hy * hy);
            float span = Math.min(1f, ax / 16.5f);
            float th = 3f * (1f - (float) Math.pow(span, 2.2)) + 0.4f;
            if (hy > 0f && ax < 16.5f && Math.abs(r - 18f) < th) {
                boolean top = r - 18f > th - 1.1f;
                float u = Math.max(0f, (ax - 4f) / 12.5f);
                c.style(u, top ? 0.3f : r - 18f < -th + 1f ? -0.15f : 0f, span < 0.75f ? 2 : 1);
                return;
            }
            // Haft: indigo with a lit stripe and blue bands.
            if (ax < 1f && y >= -6f && y < 23f) {
                boolean band = (y >= 3f && y < 4f) || (y >= 13f && y < 14f);
                c.fixed(band ? 0xFF5A6CE0 : x > 0 ? 0xFF4E43C2 : 0xFF3A2C8F, 2);
            }
        });
    }

    // ------------------------------------------------------------ Inferno Axe

    /** A stone-headed axe with a jagged flame blade, checkered haft and spiked pommel. */
    private static VoxelArt infernoAxe() {
        float[] spikeC = {0f, -9f, 0f, -12.6f};
        float[] spikeL = {-1.2f, -9f, -3.2f, -11.6f};
        float[] spikeR = mirror(spikeL);
        float[] hornL = {-2f, 32.5f, -3f, 35.5f, -3.8f, 38.6f};
        float[] hornR = mirror(hornL);
        float[] back = {3f, 27.5f, 5.5f, 28.2f, 7.6f, 29.4f};
        float[] t = new float[1];
        return new VoxelArt(V, -18, -14, 9, 40, (x, y, c) -> {
            float ax = Math.abs(x);
            // Spiked pommel.
            if (ax < 1.7f && y >= -9f && y < -6.5f) {
                c.fixed(x < 0 ? 0xFF5A5A66 : 0xFF3B3B45, 3);
                return;
            }
            if (y < -8.5f && (VoxelArt.stroke(x, y, spikeC, 0.8f, 0.25f, t)
                    || VoxelArt.stroke(x, y, x < 0 ? spikeL : spikeR, 0.7f, 0.2f, t))) {
                c.fixed(t[0] > 0.6f ? 0xFF6E6E7A : 0xFF3B3B45, 2);
                return;
            }
            // Horns and back spike.
            if (y > 32f && VoxelArt.stroke(x, y, x < 0 ? hornL : hornR, 0.9f, 0.25f, t)) {
                c.fixed(t[0] > 0.6f ? 0xFF6E6E7A : 0xFF45454F, 2);
                return;
            }
            if (x > 2.5f && VoxelArt.stroke(x, y, back, 0.9f, 0.25f, t)) {
                c.fixed(t[0] > 0.6f ? 0xFF6E6E7A : 0xFF45454F, 2);
                return;
            }
            // Stone head.
            float sy = y - 27f;
            if (ax < 3.2f && Math.abs(sy) < 5.8f && ax + Math.abs(sy) < 8f) {
                int h = VoxelArt.hash((int) Math.floor(x), (int) Math.floor(y));
                int col = h % 5 == 0 ? 0xFF4C4C58 : h % 7 == 0 ? 0xFF2E2E36 : 0xFF3B3B45;
                c.fixed(x > 2.2f || sy > 4.8f ? ColorUtil.lerp(col, 0xFF000000, 0.2f) : col, 3);
                return;
            }
            // Haft: red-brown with an orange checker.
            if (ax < 1f && y >= -6.5f && y < 30f) {
                boolean check = (((x > 0 ? 1 : 0) + (int) Math.floor(y / 2f)) & 1) == 0;
                c.fixed(check ? 0xFFFF7A2A : 0xFF8A2A3A, 2);
                return;
            }
            // Flame blade fanning out to -X, its rim cut into upward-licking tongues.
            float fx = x + 3f;
            float fy = y - 27f;
            if (fx < -0.2f) {
                float r = (float) Math.sqrt(fx * fx + fy * fy);
                float ang = (float) Math.atan2(fy, -fx);
                if (Math.abs(ang) < 1.05f) {
                    float saw = Kit.fract(ang * 2.9f + 0.35f);
                    float rim = 9.6f + 4.6f * saw * saw - 1.8f * ang * ang;
                    if (r < rim) {
                        float u = r / rim;
                        boolean edge = rim - r < 1.3f;
                        c.style(u, edge ? 0.2f : 0f, u < 0.55f ? 2 : 1);
                        if (u > 0.5f) {
                            c.glowing();
                        }
                    }
                }
            }
        });
    }

    // ------------------------------------------------------------ Cinder Scythe

    /** A reaper's scythe: mottled fire blade with a pale jagged spine, ridged slate haft. */
    private static VoxelArt cinderScythe() {
        float[] blade = {0f, 38.5f, -6f, 40f, -12f, 38f, -16.5f, 32.5f, -18.5f, 25f, -18.8f, 17f, -17.6f, 10f, -15.8f, 5.5f};
        float[] hook = {-1.5f, 40.5f, 0.5f, 43.5f, 3.5f, 45.5f};
        float[][] spikes = {{-1f, -9f, -3f, -11.5f}, {1f, -9f, 3f, -11f}, {0f, -10f, 0.5f, -12.8f}};
        float[] t = new float[2];
        return new VoxelArt(1f / 36f, -21, -14, 6, 48, (x, y, c) -> {
            float cx = 0.8f * (float) Math.sin((y + 7f) / 44f * Math.PI);
            float hx = x - cx;
            // Pale spiked pommel.
            float py = y + 8.5f;
            if (Math.abs(x) / 2f + Math.abs(py) / 2f <= 1f) {
                c.fixed(x < 0 ? 0xFFE6FAF5 : 0xFFB9D7E8, 3);
                c.glowing();
                return;
            }
            if (y < -8f) {
                for (float[] sp : spikes) {
                    if (VoxelArt.stroke(x, y, sp, 0.75f, 0.2f, t)) {
                        c.fixed(0xFFD6F2EC, 2);
                        c.glowing();
                        return;
                    }
                }
            }
            // Hook spike over the head.
            if (y > 39.5f && VoxelArt.stroke(x, y, hook, 1.3f, 0.3f, t)) {
                c.fixed(t[0] > 0.55f ? 0xFFE8203A : 0xFFFF7A1A, 2);
                c.glowing();
                return;
            }
            // Socket.
            if (Math.abs(x) < 2.2f && y >= 33f && y < 40.5f) {
                c.fixed(patch(x, y, 2) > 0.7f ? 0xFFA8E6CF : x < 0 ? 0xFFB5C3DE : 0xFF8E9BB8, 3);
                return;
            }
            // Blade.
            if (VoxelArt.blade(x, y, blade, 5.4f, 0.4f, t)) {
                float along = t[0];
                float side = t[1];
                float jag = 0.22f * Kit.fract(along * 14f);
                if (side < -0.42f + jag && along < 0.8f) {
                    c.fixed(patch(x, y, 2) > 0.55f ? 0xFFA8E6CF : 0xFFA9B8D9, 2);
                    return;
                }
                float u = Math.max(0f, Math.min(1f, along * 0.85f + 0.3f * patch(x, y, 2) - 0.12f));
                boolean edge = side > 0.68f;
                c.style(u, edge ? 0.25f : 0f, edge ? 1 : 2);
                c.glowing();
                return;
            }
            // Ridged slate haft.
            if (y >= -7f && y < 33f) {
                float ah = Math.abs(hx);
                if (ah < 1f) {
                    c.fixed(hx < 0 ? 0xFF2C3446 : 0xFF374458, 2);
                } else if (ah < 2f && Math.floorMod((int) Math.floor(y), 3) == 0
                        && (Math.floorMod((int) Math.floor(y) / 3, 2) == 0) == (hx < 0)) {
                    c.fixed(0xFF3F5E66, 2);
                }
            }
        });
    }

    // ------------------------------------------------------------ Frost Scythe

    /** An ice scythe: mottled ice-blue blade with a white edge, navy haft, checkered gem. */
    private static VoxelArt frostScythe() {
        float[] blade = {-1f, 38f, -7.5f, 39.5f, -13.5f, 37f, -17.5f, 31f, -19.2f, 23.5f, -19f, 15.5f, -17.4f, 9f, -15.2f, 4.5f};
        float[] fin = {-0.5f, 40f, 1f, 43f, 3f, 45f};
        float[] hookPts = {1f, 30.5f, 2.6f, 30.5f, 2.6f, 28.2f};
        float[] point = {0.2f, -12f, 0.4f, -14.2f};
        float[] t = new float[2];
        return new VoxelArt(1f / 36f, -22, -15, 6, 47, (x, y, c) -> {
            float ax = Math.abs(x);
            // Banded pommel and point.
            if (ax < 1.4f && y >= -12f && y < -8f) {
                c.fixed((((int) Math.floor(y)) & 1) == 0 ? 0xFF9EE8FF : 0xFF5B8CF0, 3);
                c.glowing();
                return;
            }
            if (y < -11.5f && VoxelArt.stroke(x, y, point, 0.7f, 0.2f, t)) {
                c.fixed(0xFFEFFBFF, 2);
                c.glowing();
                return;
            }
            // Fin on top.
            if (y > 39.5f && VoxelArt.stroke(x, y, fin, 1.4f, 0.4f, t)) {
                c.fixed(t[0] > 0.6f ? 0xFFEFFBFF : 0xFFC9F3FF, 2);
                return;
            }
            // Head with a checkered gem.
            float gx = x - 0.2f;
            float gy = y - 36.5f;
            if (Math.abs(gx) + Math.abs(gy) < 2f) {
                int i = (int) Math.floor(x);
                int j = (int) Math.floor(y);
                c.fixed(((i + j) & 1) == 0 ? 0xFF6E7BF2 : 0xFFE6F4FF, 4);
                c.glowing();
                return;
            }
            if (ax < 2.6f && y >= 32f && y < 40.5f) {
                c.fixed(x < 0.5f ? 0xFFBDEFFF : 0xFF9FD8F5, 3);
                return;
            }
            // Blade.
            if (VoxelArt.blade(x, y, blade, 5.6f, 0.4f, t)) {
                float side = t[1];
                if (side > 0.55f) {
                    c.fixed(0xFFEFFBFF, 1);
                    c.glowing();
                    return;
                }
                if (side < -0.62f && t[0] < 0.7f) {
                    c.fixed(0xFFD8F7FF, 2);
                    return;
                }
                float u = Math.max(0f, Math.min(1f, 0.15f + 0.7f * patch(x + 1f, y, 3) + 0.2f * t[0] - 0.1f));
                c.style(u, 0f, 2);
                return;
            }
            // Rings and hook below the head.
            if (ax < 1.9f && ((y >= 28f && y < 29f) || (y >= 24.5f && y < 25.5f))) {
                c.fixed(0xFFB7C3E8, 3);
                return;
            }
            if (x > 1f && VoxelArt.stroke(x, y, hookPts, 0.55f, 0.5f, t)) {
                c.fixed(0xFFB7C3E8, 2);
                return;
            }
            // Navy haft.
            if (ax < 1f && y >= -8f && y < 32f) {
                int h = VoxelArt.hash((int) Math.floor(x), (int) Math.floor(y));
                c.fixed(h % 9 == 0 ? 0xFF5A3C8C : x < 0 ? 0xFF2B3470 : 0xFF353F85, 2);
            }
        });
    }

    // ------------------------------------------------------------ Sunsteel Axe

    /** A silver axe with a flared ember-to-cream blade, a small back blade, horns and a sun gem. */
    private static VoxelArt sunsteelAxe() {
        float[] hornL = {-1.5f, 31.5f, -3.5f, 35f, -6.5f, 36.5f};
        float[] hornC = {1f, 31.5f, 1.6f, 35f, 0.8f, 38f};
        float[] clawA = {0f, -6f, -1.5f, -8f, -1f, -10.5f};
        float[] clawB = {0.5f, -7f, 2f, -8.5f};
        float[] t = new float[1];
        return new VoxelArt(V, -19, -12, 11, 39, (x, y, c) -> {
            float ax = Math.abs(x);
            // Red gem and claw pommel.
            float rx = x - 2.2f;
            float ry = y + 10f;
            if (Math.abs(rx) + Math.abs(ry) < 1.6f) {
                c.fixed(Math.abs(rx) + Math.abs(ry) < 0.8f ? 0xFFFF8A3A : 0xFFE0443A, 3);
                c.glowing();
                return;
            }
            if (y < -5.5f && (VoxelArt.stroke(x, y, clawA, 1.1f, 0.6f, t) || VoxelArt.stroke(x, y, clawB, 0.9f, 0.6f, t))) {
                c.fixed(x < 0 ? 0xFFDCE4F2 : 0xFFA9B4CC, 3);
                return;
            }
            // Horns.
            if (y > 31f && (VoxelArt.stroke(x, y, hornL, 1f, 0.35f, t) || VoxelArt.stroke(x, y, hornC, 0.9f, 0.3f, t))) {
                c.fixed(0xFFF2F6FF, 2);
                return;
            }
            // Head with a sun gem.
            float gy = y - 26.5f;
            float gd = ax + Math.abs(gy);
            if (gd < 2.2f) {
                c.fixed(gd < 1f ? 0xFFFFE9B0 : 0xFFFF8A3A, 4);
                c.glowing();
                return;
            }
            if (ax < 3.6f && y >= 20f && y < 32f && ax + Math.abs(y - 26f) < 8.6f) {
                c.fixed(x < -1f ? 0xFFDCE4F2 : x > 2f ? 0xFF8E9AB6 : 0xFFB9C4DA, 3);
                return;
            }
            // Main blade, flaring up and down to a bearded point.
            if (x < -3.4f) {
                float d = -x - 3.6f;
                float edge = -17f + 0.02f * (y - 20f) * (y - 20f);
                float top = 31f + 0.32f * d;
                float bottom = 20.5f - 12.5f * (float) Math.pow(Math.max(0f, d) / 13.5f, 1.6);
                if (x > edge && y < top && y > bottom) {
                    float u = 1f - Math.min(1f, (x - edge) / 9f);
                    boolean rim = x - edge < 1f;
                    c.style(u, rim ? 0.2f : 0f, u > 0.75f ? 1 : 2);
                    if (rim) {
                        c.glowing();
                    }
                    return;
                }
            }
            // Back blade.
            if (x > 3.4f) {
                float d = x - 3.6f;
                float edge = 8.6f - 0.08f * (y - 29.5f) * (y - 29.5f);
                if (x < edge && y < 33f + 0.5f * d && y > 25f + 0.25f * d) {
                    float u = 1f - Math.min(1f, (edge - x) / 4f);
                    c.style(u, edge - x < 1f ? 0.2f : 0f, 2);
                    return;
                }
            }
            // Knobbly silver handle.
            if (y >= -6f && y < 20f) {
                boolean ring = Math.floorMod((int) Math.floor(y), 4) == 0;
                if (ring && ax < 1.7f) {
                    c.fixed(x < 0 ? 0xFFE6ECF7 : 0xFFB3BDD2, 3);
                } else if (ax < 1f) {
                    c.fixed(x < 0 ? 0xFFB9C4DA : 0xFF8C96B0, 2);
                }
            }
        });
    }

    // ------------------------------------------------------------ Abyss Sickle

    /** A one-handed hooked blade: deep-sea navy with a bright inner edge, wrapped grip. */
    private static VoxelArt abyssSickle() {
        float[] blade = {0f, 15f, -4f, 18.8f, -8.6f, 18f, -11.2f, 13.8f, -11.4f, 8.6f, -9.6f, 4.4f};
        float[] spike = {1f, 15.5f, 3.4f, 18.5f, 4.4f, 21f};
        float[] tip = {0f, -7.5f, -1.2f, -9.2f};
        float[] t = new float[2];
        return new VoxelArt(1f / 24f, -14, -10, 7, 23, (x, y, c) -> {
            float ax = Math.abs(x);
            float py = y + 6.5f;
            if (ax / 1.3f + Math.abs(py) / 1.6f <= 1f) {
                c.fixed(0xFF2F8A96, 3);
                return;
            }
            if (y < -7f && VoxelArt.stroke(x, y, tip, 0.6f, 0.2f, t)) {
                c.fixed(0xFF7FE6FF, 2);
                c.glowing();
                return;
            }
            if (y > 15f && x > 0.5f && VoxelArt.stroke(x, y, spike, 0.9f, 0.25f, t)) {
                c.fixed(t[0] > 0.7f ? 0xFF7FE6FF : 0xFF2B3E6B, 2);
                return;
            }
            if (ax < 1.8f && y >= 12f && y < 15.5f) {
                c.fixed(y >= 14.5f ? 0xFF3FA7B5 : 0xFF2B3E6B, 3);
                return;
            }
            if (VoxelArt.blade(x, y, blade, 3.2f, 0.35f, t)) {
                float side = t[1];
                if (side > 0.45f) {
                    c.fixed(0xFFDFFBFF, 1);
                    c.glowing();
                    return;
                }
                float u = Math.min(1f, t[0] * 0.5f + (side > 0.1f ? 0.45f : 0f));
                c.style(u, side < -0.6f ? -0.2f : 0f, 2);
                return;
            }
            if (ax < 1f && y >= -5f && y < 12f) {
                boolean wrap = Math.floorMod((int) Math.floor(y) + (x > 0 ? 1 : 0), 3) == 0;
                c.fixed(wrap ? 0xFF2F6F7A : 0xFF1F2747, 2);
            }
        });
    }

    // ------------------------------------------------------------ Twinblade Axe

    /** A double-bladed steel axe: flared, speckled wings with pale edges, maroon haft, gold grip wrap. */
    private static VoxelArt twinbladeAxe() {
        return new VoxelArt(V, -15, -9, 15, 38, (x, y, c) -> {
            float ax = Math.abs(x);
            int fy = (int) Math.floor(y);
            // Steel end cap.
            if (ax < 1.5f && y >= -8f && y < -5.5f) {
                c.fixed(y < -7f ? 0xFFD8E4F5 : x < 0 ? 0xFFC3CCDD : 0xFF9AA4B8, 3);
                return;
            }
            // Top knob with ridges.
            if (ax < 1.8f && y >= 32f && y < 36f) {
                c.fixed((fy & 1) == 0 ? 0xFFD3DCEB : 0xFF9AA4B8, 3);
                return;
            }
            // Socket and collar.
            if (ax < 1.9f && y >= 21.5f && y < 23f) {
                c.fixed(x < 0 ? 0xFFD8E4F5 : 0xFFAEB8CA, 3);
                return;
            }
            if (ax < 1.6f && y >= 23f && y < 32f) {
                c.fixed(x < -0.5f ? 0xFFC9D2E2 : 0xFFA9B3C6, 3);
                return;
            }
            // Twin blades, flaring out from the socket.
            float d = ax - 1.6f;
            if (d > 0f) {
                float dy = y - 27.5f;
                float edge = 13.5f - 0.03f * dy * dy;
                float half = 1.4f + 0.11f * d * d + 1.1f * Kit.fract(d / 2.2f) * Math.min(1f, d / 5f);
                boolean hole = d > 0.8f && d < 2.6f && Math.abs(dy) < 0.9f;
                if (ax < edge && Math.abs(dy) < half && !hole) {
                    float u = Math.min(1f, d / Math.max(1f, edge - 1.6f));
                    boolean rim = edge - ax < 1.2f;
                    boolean speck = VoxelArt.hash((int) Math.floor(x), fy) % 11 == 0;
                    c.style(u, rim ? 0.18f : speck ? -0.22f : 0f, d < 7f ? 2 : 1);
                    if (rim) {
                        c.glowing();
                    }
                    return;
                }
            }
            // Maroon haft with chevrons, gold wrap at the grip.
            if (ax < 1f && y >= -5.5f && y < 21.5f) {
                int k = Math.floorMod(fy + (x > 0 ? 1 : 0), 4);
                if (y >= -1.5f && y < 6.5f) {
                    c.fixed(k == 0 ? 0xFF8A5A24 : x < 0 ? 0xFFD9A54A : 0xFFB58232, 2);
                } else {
                    c.fixed(k == 0 ? 0xFF3E1020 : x < 0 ? 0xFF6E2234 : 0xFF5A1A2A, 2);
                }
            }
        });
    }

    // ------------------------------------------------------------ Harvest Scythe

    /** A farm scythe: long thin steel blade with patina on the spine, wooden snath with two grips. */
    private static VoxelArt harvestScythe() {
        float[] blade = {-1f, 41.5f, -8f, 39.5f, -14.5f, 34.5f, -19.5f, 27.5f, -22.5f, 19.5f, -24f, 12f};
        float[] lowGrip = {1f, -2f, 3.6f, -4.4f};
        float[] t = new float[2];
        return new VoxelArt(1f / 36f, -27, -12, 7, 45, (x, y, c) -> {
            float ax = Math.abs(x);
            int fy = (int) Math.floor(y);
            // Steel cap.
            if (ax < 1.4f && y >= 40f && y < 43f) {
                c.fixed(x < 0 ? 0xFFDCE4F2 : 0xFFB7C3D6, 3);
                return;
            }
            // Blade.
            if (VoxelArt.blade(x, y, blade, 3.3f, 0.45f, t)) {
                float side = t[1];
                if (side < -0.05f && patch(x, y, 2) > 0.62f) {
                    c.fixed(0xFF8C7F86, 2);
                    return;
                }
                boolean edge = side > 0.6f;
                c.style((side + 1f) * 0.5f, edge ? 0.15f : 0f, edge ? 1 : 2);
                if (edge) {
                    c.glowing();
                }
                return;
            }
            // Grips.
            if (y >= 20f && y < 21.5f && x > 0.8f && x < 5.2f) {
                c.fixed(x < 2f ? 0xFFB7C3D6 : 0xFFD9995A, 3);
                return;
            }
            if (y < -1.5f && x > 0.8f && VoxelArt.stroke(x, y, lowGrip, 0.75f, 0.7f, t)) {
                c.fixed(t[0] < 0.25f ? 0xFFB7C3D6 : 0xFFD9995A, 3);
                return;
            }
            // Wooden snath with streaks and rings.
            if (ax < 1f && y >= -10f && y < 40f) {
                int h = VoxelArt.hash((int) Math.floor(x), fy);
                boolean ring = Math.floorMod(fy, 9) == 0;
                c.fixed(ring ? 0xFFA05A34 : h % 8 == 0 ? 0xFF9A4E36 : x < 0 ? 0xFFC98A4E : 0xFFB0743E, 2);
            }
        });
    }

    static float[] mirror(float[] pts) {
        float[] m = pts.clone();
        for (int i = 0; i < m.length; i += 2) {
            m[i] = -m[i];
        }
        return m;
    }
}
