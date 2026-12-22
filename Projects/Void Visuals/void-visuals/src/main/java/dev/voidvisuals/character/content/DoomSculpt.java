package dev.voidvisuals.character.content;

import dev.voidvisuals.character.mesh.Mesh;
import dev.voidvisuals.character.mesh.MeshBuilder;
import dev.voidvisuals.character.mesh.Surface;

/**
 * Doom's shapes, sculpted from curves and formulas: no model file is loaded. Every part is in its own
 * local space (see {@link dev.voidvisuals.character.Part}): the head and body pivot at the neck,
 * arms at the shoulder, legs at the hip; +Y up, +Z forward, +X the wearer's left.
 */
final class DoomSculpt {
    private static final float PI = (float) Math.PI;

    private DoomSculpt() {
    }

    // ------------------------------------------------------------------ helpers

    private static float exp(float v) {
        return (float) Math.exp(v);
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private static float cos(float v) {
        return (float) Math.cos(v);
    }

    /** A bell of height 1 at 0. */
    private static float bell(float v, float width) {
        float d = v / width;
        return exp(-d * d);
    }

    static float ramp(float from, float to, float v) {
        float t = Math.max(0f, Math.min(1f, (v - from) / (to - from)));
        return t * t * (3f - 2f * t);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** Stable noise 0..1 for ragged edges. */
    private static float noise(int seed) {
        int x = seed * 0x9E3779B1;
        x ^= x >>> 15;
        x *= 0x85EBCA77;
        x ^= x >>> 13;
        return (x & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Values evenly spaced over 0..1, joined with a curve. */
    private static float curve(float t, float... v) {
        float p = Math.max(0f, Math.min(1f, t)) * (v.length - 1);
        int i = Math.min(v.length - 2, (int) p);
        return MeshBuilder.spline(v[Math.max(0, i - 1)], v[i], v[i + 1], v[Math.min(v.length - 1, i + 2)], p - i);
    }

    /** Like {@link #curve} around a circle: the last value joins the first. */
    private static float round(float t, float... v) {
        int n = v.length;
        float p = (t - (float) Math.floor(t)) * n;
        int i = (int) p % n;
        return MeshBuilder.spline(v[(i + n - 1) % n], v[i], v[(i + 1) % n], v[(i + 2) % n], p - (int) p);
    }

    // ------------------------------------------------------------------ head

    /** Middle of the hood's opening. */
    private static final float FACE_Y = 0.156f;

    static Mesh head() {
        MeshBuilder m = new MeshBuilder();
        m.surface(Surface.STEEL).sheet(40, MASK_ROWS, (u, v, out) -> mask(m, u, v, out), 0f, 0.16f, -0.1f);
        float[] p = new float[4];
        for (int side = 0; side < 2; side++) {
            m.mirror(side == 1);
            // The eyes, set back in their slits.
            m.surface(Surface.SKIN).ball(0.041f, 0.199f, 0.074f, 0.024f, 0.012f, 0.012f, 10, 5, 2f);
            m.surface(Surface.EYE).ball(0.040f, 0.199f, 0.0790f, 0.0060f, 0.0060f, 0.0070f, 8, 5, 2f);
            // Rivets down the jaw and beside the brow.
            m.surface(Surface.STEEL);
            float[][] rivets = {{0.091f, 0.150f}, {0.086f, 0.118f}, {0.076f, 0.088f}, {0.060f, 0.062f}};
            for (float[] r : rivets) {
                maskAt(null, r[0], r[1], p);
                m.ball(p[0], p[1], p[2] + 0.001f, 0.0046f, 0.0046f, 0.0040f, 6, 4, 2f);
            }
        }
        m.mirror(false);
        // The round boss on the forehead: a ring around a button.
        float[][] ring = new float[18][];
        for (int i = 0; i < ring.length; i++) {
            float a = i * 2f * PI / ring.length;
            maskAt(null, cos(a) * 0.0165f, 0.262f + sin(a) * 0.0165f, p);
            ring[i] = new float[]{p[0], p[1], p[2] + 0.001f, 0.0042f, 0.72f};
        }
        m.tube(6, true, 0, 0f, ring);
        maskAt(null, 0f, 0.262f, p);
        m.ball(0f, 0.262f, p[2] - 0.001f, 0.0085f, 0.0085f, 0.0060f, 10, 5, 2f);
        hood(m);
        return m.build();
    }

    private static void mask(MeshBuilder m, float u, float v, float[] out) {
        // Finer in the middle of the face, where the detail is.
        float s = u * 2f - 1f;
        float x = 0.128f * (0.72f * s + 0.28f * s * s * s);
        float y = maskRow(Math.round(v * MASK_ROWS));
        x *= jaw(y);
        // Bend the rows along the brow and the eyes, so their edges come out clean.
        float f = Math.abs(x);
        y += 0.33f * f * bell(y - 0.204f, 0.050f);
        maskAt(m, x, y, out);
    }

    /** Rows are packed around the mouth and the eyes: {from, to, rows}. */
    private static final float[][] MASK_BANDS = {{0.018f, 0.084f, 8}, {0.084f, 0.130f, 13}, {0.130f, 0.182f, 7},
            {0.182f, 0.226f, 15}, {0.226f, 0.306f, 8}};
    private static final int MASK_ROWS = 51;

    private static float maskRow(int row) {
        for (float[] b : MASK_BANDS) {
            if (row <= b[2]) {
                return mix(b[0], b[1], row / b[2]);
            }
            row -= (int) b[2];
        }
        return MASK_BANDS[MASK_BANDS.length - 1][1];
    }

    /** The face narrows toward the chin. */
    private static float jaw(float y) {
        return curve((y - 0.018f) / 0.307f, 0.50f, 0.74f, 0.90f, 0.99f, 1f, 0.95f, 0.86f, 0.70f);
    }

    /** The iron mask: a curved plate with everything on it raised or cut by formula. */
    private static void maskAt(MeshBuilder m, float x, float y, float[] out) {
        float f = Math.abs(x);
        float half = 0.130f * jaw(y);
        float around = Math.min(0.999f, f / half);
        float z = 0.012f + 0.105f * (float) Math.pow(1f - Math.pow(around, 2.5), 0.55);
        // Leans back over the forehead and tucks in under the chin.
        z -= 0.050f * (float) Math.pow(Math.max(0f, (y - 0.225f) / 0.10f), 2);
        z -= 0.022f * (float) Math.pow(Math.max(0f, (0.075f - y) / 0.057f), 2);
        float shade = 1f;

        // The scowl: heavy brows running down to the nose.
        float brow = 0.2145f + 0.40f * f - 1.2f * f * f;
        float over = y - brow;
        float browLen = 1f - ramp(0.080f, 0.108f, f);
        z += browLen * 0.017f * (over > 0f ? bell(over, 0.021f) : bell(over, 0.0075f));
        shade -= 0.30f * browLen * bell(over - 0.026f, 0.006f);
        // Creases between the brows.
        float crease = bell(f - 0.0085f, 0.0032f) * ramp(0.212f, 0.222f, y) * (1f - ramp(0.236f, 0.252f, y));
        z -= 0.006f * crease;
        shade -= 0.45f * crease;

        // Eye slits, slanted with the brows.
        float ex = (f - 0.041f) / 0.0215f;
        float ey = (y - 0.198f - 0.26f * (f - 0.041f)) / (0.0074f + 0.001f * ex);
        float eye = ex * ex * ex * ex + ey * ey;
        float hole = 1f - ramp(0.55f, 1.15f, eye);
        z -= 0.050f * hole;
        shade -= 0.55f * bell(eye - 1.25f, 0.42f);
        if (m != null && eye < 0.95f) {
            m.paint = Surface.DARK;
        }
        // Bags under the eyes.
        z += 0.004f * bell(y - 0.176f + 0.12f * (f - 0.043f), 0.006f) * bell(f - 0.045f, 0.026f);

        // Nose: a wedge that widens to the tip, then cuts back under.
        float down = Math.max(0f, Math.min(1f, (0.214f - y) / 0.068f));
        float width = mix(0.0095f, 0.0215f, down * down);
        float ridge = Math.max(0f, 1f - (float) Math.pow(f / width, 1.7));
        float tip = ramp(0.1385f, 0.1465f, y);
        z += ridge * mix(0.010f, 0.036f, down) * tip * (1f - ramp(0.216f, 0.232f, y));
        shade -= 0.50f * bell(f - width - 0.0015f, 0.0040f) * tip * (1f - ramp(0.196f, 0.212f, y));
        shade -= 0.60f * bell(y - 0.1375f, 0.0045f) * (1f - ramp(0.014f, 0.024f, f));

        // Cheekbones, and the hollow plate line below them.
        z += 0.009f * bell(y - 0.163f - 0.10f * f, 0.016f) * bell(f - 0.074f, 0.026f);
        float line = y - (0.146f - 0.95f * (f - 0.026f));
        float cut = bell(line, 0.0042f) * ramp(0.022f, 0.032f, f) * (1f - ramp(0.066f, 0.078f, f));
        z -= 0.0075f * cut;
        shade -= 0.60f * cut;
        z -= 0.006f * bell(y - 0.122f, 0.020f) * bell(f - 0.072f, 0.018f);

        // The turned-down mouth with its grille.
        float my = y - (0.1085f - 11f * f * f);
        float mx = f / 0.041f;
        float slot = mx * mx * mx * mx + (my / 0.0125f) * (my / 0.0125f);
        float open = 1f - ramp(0.60f, 1.05f, slot);
        float lips = bell(slot - 1.5f, 0.55f) * (1f - open);
        z += 0.0060f * lips;
        shade -= 0.45f * bell(slot - 1.02f, 0.22f);
        if (open > 0f) {
            float bar = 0.5f + 0.5f * cos(x / 0.0118f * 2f * PI);
            bar = ramp(0.45f, 0.75f, bar);
            z -= open * (0.017f - 0.013f * bar);
            shade *= mix(1f, 0.25f + 0.60f * bar, open);
        }

        // Chin block.
        z += 0.012f * ramp(0.036f, 0.046f, y) * (1f - ramp(0.066f, 0.076f, y)) * (1f - ramp(0.024f, 0.036f, f));
        z += 0.004f * bell(f, 0.020f) * bell(y - 0.082f, 0.012f);
        float chinEdge = bell(y - 0.0745f, 0.0035f) * (1f - ramp(0.030f, 0.040f, f));
        shade -= 0.45f * chinEdge;

        // Seams running up the forehead.
        float seam = bell(f - 0.052f, 0.0030f) * ramp(0.246f, 0.256f, y);
        z -= 0.005f * seam;
        shade -= 0.5f * seam;

        // Hollow cheeks, a shadow under the hood's brim and along its sides.
        shade -= 0.34f * bell(y - 0.120f, 0.024f) * bell(f - 0.066f, 0.016f);
        shade *= 1f - 0.60f * ramp(0.50f, 0.95f, around);
        shade *= 1f - 0.40f * ramp(0.235f, 0.300f, y);
        out[0] = x;
        out[1] = y;
        out[2] = z;
        out[3] = Math.max(0.12f, shade);
    }

    /**
     * The hood, as rings around the face: from the opening's rolled edge, out over the widest line
     * and closing behind the head. Angles start at the wearer's left and run up over the top.
     */
    private static void hood(MeshBuilder m) {
        // Opening and outline, as distance from the middle of the face every 22.5 degrees.
        float[] open = {0.098f, 0.091f, 0.087f, 0.098f, 0.124f, 0.154f, 0.121f, 0.104f,
                0.099f, 0.104f, 0.112f, 0.122f, 0.130f, 0.121f, 0.112f, 0.104f};
        float[] wide = {0.166f, 0.168f, 0.176f, 0.198f, 0.219f, 0.206f, 0.184f, 0.172f,
                0.168f, 0.190f, 0.211f, 0.196f, 0.182f, 0.196f, 0.211f, 0.190f};
        // How far forward the edge reaches: the top hangs over the brow.
        float[] edge = {0.092f, 0.108f, 0.132f, 0.146f, 0.150f, 0.146f, 0.130f, 0.106f,
                0.092f, 0.092f, 0.104f, 0.118f, 0.126f, 0.118f, 0.104f, 0.092f};
        m.surface(Surface.CLOTH).grid(44, 17, true, (u, v, out) -> {
            float o = round(u, open);
            float w = round(u, wide);
            float z0 = round(u, edge);
            float a = u * 2f * PI;
            float t = curve(v, 0f, 0.16f, 0.52f, 0.86f, 1.00f, 0.99f, 0.90f, 0.70f, 0.38f, 0f);
            float r = v <= 4f / 9f ? mix(o, w, Math.max(0f, t)) : w * t;
            float z = curve(v, z0, z0 + 0.020f, z0 - 0.004f, z0 * 0.50f, 0.006f, -0.052f, -0.102f, -0.138f, -0.160f, -0.168f);
            // Soft folds running back from the opening, stronger under the chin.
            float fold = sin(a * 5f + 2.2f * sin(v * 5f) + 0.7f) * bell(v - 0.42f, 0.22f);
            float under = Math.max(0f, -sin(a));
            r += 0.0045f * fold + 0.006f * under * sin(v * 26f) * bell(v - 0.25f, 0.18f);
            out[0] = cos(a) * r;
            out[1] = FACE_Y + sin(a) * r;
            out[2] = z;
            out[3] = 1f - 0.16f * Math.max(0f, -fold) - 0.22f * under * Math.max(0f, -sin(v * 26f)) * bell(v - 0.25f, 0.18f);
        });
        // The dark inside, from the edge back past the mask.
        m.surface(Surface.LINING).inside(44, 3, true, (u, v, out) -> {
            float a = u * 2f * PI;
            float r = round(u, open) * mix(1f, 1.12f, v);
            out[0] = cos(a) * r;
            out[1] = FACE_Y + sin(a) * r;
            out[2] = mix(round(u, edge), -0.02f, v);
            out[3] = mix(0.75f, 0.15f, v);
        });
    }

    // ------------------------------------------------------------------ body

    /** Rows of the tunic above and below the belt: y, half width, half depth, x, z. */
    private static final float[][] CHEST = {
            {0.034f, 0.112f, 0.100f}, {-0.010f, 0.130f, 0.110f, 0f, 0.003f}, {-0.048f, 0.170f, 0.118f, 0f, 0.004f},
            {-0.085f, 0.216f, 0.127f, 0f, 0.004f}, {-0.135f, 0.240f, 0.134f, 0f, 0.005f},
            {-0.200f, 0.243f, 0.142f, 0f, 0.007f}, {-0.280f, 0.229f, 0.136f, 0f, 0.005f},
            {-0.360f, 0.208f, 0.124f, 0f, 0.002f}, {-0.420f, 0.193f, 0.115f}, {-0.480f, 0.189f, 0.112f}};
    private static final float[][] SKIRT = {
            {-0.475f, 0.189f, 0.114f}, {-0.540f, 0.200f, 0.124f}, {-0.620f, 0.212f, 0.134f},
            {-0.700f, 0.222f, 0.143f}, {-0.770f, 0.229f, 0.150f}, {-0.830f, 0.235f, 0.156f}};
    private static final float[][] SKIRT_INSIDE = {
            {-0.560f, 0.178f, 0.102f}, {-0.700f, 0.204f, 0.125f}, {-0.826f, 0.227f, 0.148f}};
    /** Where the skirt starts to hang free below the belt. */
    static final float SKIRT_TOP = -0.560f;
    static final float SKIRT_HEM = -0.830f;

    static Mesh body() {
        MeshBuilder m = new MeshBuilder();
        m.surface(Surface.CLOTH);
        m.grid(44, 25, true, DoomSculpt::tunic);
        for (int side = 0; side < 2; side++) {
            m.mirror(side == 1);
            shoulderCloth(m);
            clasp(m);
        }
        m.mirror(false);
        rope(m);
        belt(m);
        holster(m);
        return m.build();
    }

    private static final float[] ROW = new float[5];

    private static void tunic(float u, float v, float[] out) {
        float t = v * (CHEST.length - 1);
        int i = Math.min(CHEST.length - 2, (int) t);
        for (int k = 0; k < 5; k++) {
            ROW[k] = MeshBuilder.spline(at(CHEST, i - 1, k), at(CHEST, i, k), at(CHEST, i + 1, k), at(CHEST, i + 2, k), t - i);
        }
        float a = u * 2f * PI;
        float c = cos(a);
        float s = sin(a);
        float x = Math.signum(c) * (float) Math.pow(Math.abs(c), 0.80);
        float z = Math.signum(s) * (float) Math.pow(Math.abs(s), 0.80);
        float px = x * ROW[1];
        float y = ROW[0];
        float fade = ramp(-0.10f, -0.17f, y) * (1f - ramp(-0.40f, -0.47f, y));
        float front = Math.max(0f, s);
        // Cloth hanging from the two clasps: shallow curves across the chest, long pulls down the sides.
        float swag = y + 0.165f - 1.5f * px * px;
        float drape = sin(swag * 78f) * bell(swag + 0.075f, 0.085f) * front * (1f - ramp(0.10f, 0.19f, Math.abs(px)));
        float pull = sin((Math.abs(px) * 1.0f + y * 0.33f) * 92f + 1.4f) * ramp(0.05f, 0.13f, Math.abs(px));
        float gather = sin(a * 13f + 1.7f * sin(a * 3f)) * ramp(-0.32f, -0.45f, y);
        float d = fade * (0.0042f * drape + 0.0048f * pull) + 0.0035f * gather;
        // The collar gathers under the hood.
        float ruck = sin((y + 0.55f * px * px) * 150f + 0.8f) * ramp(-0.115f, -0.085f, y) * (1f - ramp(-0.02f, 0.01f, y)) * front;
        d += 0.0032f * ruck;
        // Muscle under the cloth.
        d += 0.012f * front * bell(y + 0.205f, 0.055f) * bell(Math.abs(px) - 0.095f, 0.065f);
        float crease = Math.max(0f, -drape) * fade * 0.30f + Math.max(0f, -pull) * fade * 0.26f + Math.max(0f, -gather) * 0.20f * ramp(-0.32f, -0.45f, y)
                + 0.24f * Math.max(0f, -ruck);
        out[0] = px + x * d;
        out[1] = y;
        out[2] = ROW[4] + z * (ROW[2] + d);
        out[3] = (1f - crease) * (1f - 0.35f * ramp(-0.40f, -0.44f, y)) * (1f - 0.50f * ramp(-0.035f, 0.005f, y));
    }

    private static float at(float[][] rows, int i, int k) {
        float[] r = rows[Math.max(0, Math.min(rows.length - 1, i))];
        return k < r.length ? r[k] : 0f;
    }

    private static float pleat(float a) {
        return sin(a * 9f + 1.6f * sin(a * 2f + 0.6f));
    }

    static Mesh skirt() {
        MeshBuilder m = new MeshBuilder();
        for (int layer = 0; layer < 2; layer++) {
            boolean in = layer == 1;
            float[][] rows = in ? SKIRT_INSIDE : SKIRT;
            m.surface(in ? Surface.LINING : Surface.CLOTH);
            MeshBuilder.Point p = (u, v, out) -> {
                float t = v * (rows.length - 1);
                int i = Math.min(rows.length - 2, (int) t);
                float y = mix(rows[i][0], rows[i + 1][0], t - i);
                float rx = mix(rows[i][1], rows[i + 1][1], t - i);
                float rz = mix(rows[i][2], rows[i + 1][2], t - i);
                float a = u * 2f * PI;
                float loose = ramp(-0.47f, -0.80f, y);
                float d = pleat(a) * (0.0025f + 0.0085f * loose);
                float hem = 0.010f * sin(a * 5f + 0.8f) + 0.006f * sin(a * 11f);
                float c = cos(a);
                float s = sin(a);
                out[0] = Math.signum(c) * (float) Math.pow(Math.abs(c), 0.84) * (rx + d);
                out[1] = y + hem * ramp(-0.70f, SKIRT_HEM, y);
                out[2] = Math.signum(s) * (float) Math.pow(Math.abs(s), 0.84) * (rz + d);
                float crease = 1f - 0.34f * Math.max(0f, -pleat(a)) * (0.4f + 0.6f * loose);
                out[3] = in ? mix(0.25f, 0.7f, v) : crease * (1f - 0.40f * (1f - ramp(-0.525f, -0.565f, y)));
            };
            if (in) {
                m.inside(40, 3, true, p);
            } else {
                m.grid(40, 8, true, p);
            }
        }
        return m.build();
    }

    /** The cape's yoke: runs from the clasp over the shoulder, with a ragged edge standing up. */
    private static void shoulderCloth(MeshBuilder m) {
        MeshBuilder.Point top = (u, v, out) -> {
            // v runs front to back, u from the neck outward.
            float wide = ramp(-0.05f, 0.35f, v);
            float x = mix(mix(0.120f, 0.085f, wide), mix(0.190f, 0.236f, wide), u);
            float y = curve(v, -0.125f, -0.075f, -0.030f, -0.018f, -0.030f, -0.062f, -0.105f) - 0.040f * u - 0.030f * bell(u, 0.22f);
            float z = curve(v, 0.128f, 0.124f, 0.086f, 0.015f, -0.060f, -0.098f, -0.085f);
            float stand = ramp(0.10f, 0.75f, u) * bell(v - 0.46f, 0.30f);
            int k = Math.round(v * 9f);
            y += stand * (0.052f + 0.044f * noise(k * 7 + 3 + Math.round(u * 3f) * 31));
            float fold = sin(v * 30f + u * 4f);
            y += 0.004f * fold;
            out[0] = x + 0.012f * stand * (noise(k * 13 + 1) - 0.3f);
            out[1] = y;
            out[2] = z;
            out[3] = 0.94f - 0.22f * Math.max(0f, -fold);
        };
        m.surface(Surface.CLOTH).sheet(6, 18, top, 0.12f, -0.25f, 0f);
        m.surface(Surface.LINING).sheet(6, 18, (u, v, out) -> {
            top.at(u, v, out);
            out[1] -= 0.006f;
            out[3] *= 0.8f;
        }, 0.12f, 0.6f, 0f);
    }

    private static final float CLASP_X = 0.158f;
    private static final float CLASP_Y = -0.112f;
    private static final float CLASP_Z = 0.150f;

    /** The big gold disc that pins the cape. */
    private static void clasp(MeshBuilder m) {
        m.surface(Surface.GOLD);
        m.sheet(26, 10, (u, v, out) -> {
            float a = u * 2f * PI;
            // Rim, groove, then a dome.
            float r = curve(v, 1f, 1.02f, 0.96f, 0.89f, 0.84f, 0.76f, 0.60f, 0.40f, 0.20f, 0f);
            float h = curve(v, -0.022f, 0.000f, 0.010f, 0.009f, 0.003f, 0.012f, 0.021f, 0.027f, 0.030f, 0.031f);
            float dx = cos(a) * r * 0.059f;
            float dy = sin(a) * r * 0.052f;
            // Turned a little outward with the chest.
            out[0] = CLASP_X + dx + h * 0.28f;
            out[1] = CLASP_Y + dy + h * 0.10f;
            out[2] = CLASP_Z - 0.012f - dx * 0.38f + h;
            out[3] = v > 0.30f && v < 0.48f ? 0.62f : 1f;
        }, CLASP_X, CLASP_Y, CLASP_Z - 0.2f);
    }

    /** The twisted gold cord between the clasps. */
    private static void rope(MeshBuilder m) {
        int n = 46;
        float[][] path = new float[n][];
        for (int i = 0; i < n; i++) {
            float t = i / (n - 1f) * 2f - 1f;
            float x = t * 0.125f;
            path[i] = new float[]{x, -0.168f + 0.034f * t * t, 0.158f - 0.55f * x * x + 0.006f * (1f - t * t), 0.0135f, 1f};
        }
        m.surface(Surface.GOLD).tube(8, false, 2, 5.5f, path);
    }

    private static final float BELT_TOP = -0.430f;
    private static final float BELT_LOW = -0.532f;

    /** Front of the belt at x. */
    private static float beltZ(float x) {
        double k = Math.pow(Math.min(1.0, Math.abs(x) / 0.209), 2.5);
        return 0.137f * (float) Math.pow(1.0 - k, 1 / 2.5);
    }

    private static void belt(MeshBuilder m) {
        m.surface(Surface.LEATHER).loft(36, 1, 2.5f, null,
                new float[]{BELT_TOP + 0.001f, 0.186f, 0.112f, 0f, 0f, 0.4f}, new float[]{BELT_TOP, 0.203f, 0.130f, 0f, 0f, 0.95f},
                new float[]{-0.434f, 0.208f, 0.136f}, new float[]{-0.441f, 0.209f, 0.137f, 0f, 0f, 0.98f},
                new float[]{-0.444f, 0.207f, 0.135f, 0f, 0f, 0.55f}, new float[]{-0.447f, 0.209f, 0.137f},
                new float[]{-0.481f, 0.210f, 0.138f}, new float[]{-0.515f, 0.209f, 0.137f, 0f, 0f, 0.96f},
                new float[]{-0.518f, 0.207f, 0.135f, 0f, 0f, 0.55f}, new float[]{-0.521f, 0.209f, 0.137f, 0f, 0f, 0.92f},
                new float[]{-0.528f, 0.208f, 0.136f, 0f, 0f, 0.85f}, new float[]{BELT_LOW, 0.203f, 0.130f, 0f, 0f, 0.6f},
                new float[]{BELT_LOW - 0.001f, 0.186f, 0.112f, 0f, 0f, 0.3f});
        // Buckle: a rounded square frame with a prong.
        float cx = 0.004f;
        float cy = -0.481f;
        int n = 28;
        float[][] frame = new float[n][];
        for (int i = 0; i < n; i++) {
            float a = i * 2f * PI / n;
            float c = cos(a);
            float s = sin(a);
            float x = Math.signum(c) * (float) Math.pow(Math.abs(c), 0.36) * 0.056f;
            float y = Math.signum(s) * (float) Math.pow(Math.abs(s), 0.36) * 0.052f;
            frame[i] = new float[]{cx + x, cy + y, beltZ(cx + x) + 0.007f, 0.0085f};
        }
        m.surface(Surface.GOLD).tube(6, true, 0, 0f, frame);
        m.tube(7, false, 0, 0f, new float[]{cx - 0.060f, cy, beltZ(0.06f) + 0.010f, 0.0065f},
                new float[]{cx - 0.040f, cy, beltZ(0.04f) + 0.013f, 0.0055f}, new float[]{cx - 0.010f, cy, beltZ(0f) + 0.008f, 0.0045f},
                new float[]{cx + 0.010f, cy, beltZ(0f) + 0.004f, 0.0035f}, new float[]{cx + 0.013f, cy, beltZ(0f) + 0.002f, 0.0005f});
        // Holes in the strap.
        m.surface(Surface.DARK);
        for (float x : new float[]{0.024f, -0.080f, -0.106f, -0.132f}) {
            m.ball(x, cy, beltZ(x) - 0.0005f, 0.0052f, 0.0052f, 0.0022f, 6, 4, 2f);
        }
        // The loop that holds the loose end, and the end itself.
        m.surface(Surface.LEATHER);
        m.ball(0.152f, cy, beltZ(0.152f) - 0.006f, 0.014f, 0.059f, 0.020f, 12, 8, 4.5f);
        m.ball(0.112f, cy, beltZ(0.112f) - 0.004f, 0.050f, 0.042f, 0.012f, 14, 8, 5f);
    }

    /** The empty holster on the right hip. */
    private static void holster(MeshBuilder m) {
        float x = -0.218f;
        float z = 0.030f;
        m.surface(Surface.LEATHER);
        m.loft(14, 1, 2.8f, null,
                new float[]{-0.424f, 0.020f, 0.034f, x, z, 0.12f}, new float[]{-0.400f, 0.022f, 0.036f, x, z, 0.35f},
                new float[]{-0.398f, 0.028f, 0.044f, x, z}, new float[]{-0.404f, 0.032f, 0.049f, x - 0.001f, z},
                new float[]{-0.462f, 0.033f, 0.049f, x - 0.003f, z}, new float[]{-0.470f, 0.029f, 0.044f, x - 0.003f, z, 0.45f},
                new float[]{-0.474f, 0.028f, 0.042f, x - 0.003f, z, 0.75f}, new float[]{-0.560f, 0.027f, 0.039f, x - 0.008f, z - 0.002f},
                new float[]{-0.640f, 0.023f, 0.031f, x - 0.012f, z - 0.005f}, new float[]{-0.700f, 0.018f, 0.022f, x - 0.014f, z - 0.008f, 0.9f},
                new float[]{-0.712f, 0.012f, 0.014f, x - 0.014f, z - 0.008f, 0.7f}, new float[]{-0.714f, 0.001f, 0.001f, x - 0.014f, z - 0.008f, 0.6f});
        // A strap across, and its stud.
        m.loft(14, 1, 2.8f, null, new float[]{-0.545f, 0.026f, 0.038f, x - 0.007f, z - 0.002f, 0.5f},
                new float[]{-0.546f, 0.031f, 0.043f, x - 0.007f, z - 0.002f}, new float[]{-0.566f, 0.031f, 0.043f, x - 0.008f, z - 0.002f},
                new float[]{-0.567f, 0.026f, 0.038f, x - 0.008f, z - 0.002f, 0.5f});
        m.surface(Surface.GOLD).ball(x - 0.034f, -0.432f, z, 0.005f, 0.009f, 0.009f, 8, 5, 2f);
    }

    // ------------------------------------------------------------------ cape

    static final float CAPE_TOP = -0.046f;
    static final float CAPE_LOW = -1.345f;
    static final float CAPE_Z = -0.145f;

    static Mesh cape() {
        MeshBuilder m = new MeshBuilder();
        MeshBuilder.Point back = (u, v, out) -> {
            float s = u * 2f - 1f;
            float w = mix(0.232f, 0.372f, (float) Math.pow(v, 0.85));
            float deep = ramp(0.02f, 0.55f, v);
            float fold = sin(s * 10.5f + 0.9f * sin(s * 3f) + 0.5f * v);
            float fine = sin(s * 23f + 1.1f + v * 1.6f);
            float hem = 0.014f * sin(s * 7f + 0.6f) + 0.008f * sin(s * 17f);
            out[0] = s * w;
            out[1] = mix(CAPE_TOP, CAPE_LOW, v) + hem * ramp(0.85f, 1f, v) - 0.050f * s * s * (1f - v);
            out[2] = CAPE_Z + 0.055f * (1f - ramp(0f, 0.06f, v)) - 0.165f * v + (0.030f * deep + 0.004f) * fold + 0.005f * deep * fine
                    + (0.055f + 0.10f * deep) * Math.abs(s * s * s);
            out[3] = 1f - (0.10f + 0.34f * deep) * Math.max(0f, fold) - 0.10f * deep * Math.max(0f, fine);
        };
        m.surface(Surface.CLOTH).sheet(38, 18, back, 0f, -0.6f, 3f);
        m.surface(Surface.LINING).sheet(38, 18, (u, v, out) -> {
            back.at(u, v, out);
            float shade = out[3];
            out[2] += 0.007f;
            // Folds that stand out behind are hollows from the front.
            out[3] = (1.62f - shade) * mix(0.45f, 1f, ramp(0f, 0.6f, v)) * 0.95f;
        }, 0f, -0.6f, -3f);
        return m.build();
    }

    // ------------------------------------------------------------------ arms

    /** @param left the wearer's left arm; the right one is its mirror image. */
    static Mesh arm(boolean left) {
        MeshBuilder m = new MeshBuilder().mirror(!left);
        float c = 0.034f;
        m.surface(Surface.STEEL);
        // Pauldron: a dome with a rolled rim.
        m.loft(22, 1, 2.2f, null,
                new float[]{0.078f, 0.001f, 0.001f, c}, new float[]{0.075f, 0.034f, 0.034f, c}, new float[]{0.064f, 0.066f, 0.066f, c},
                new float[]{0.046f, 0.089f, 0.090f, c}, new float[]{0.020f, 0.106f, 0.108f, c}, new float[]{-0.012f, 0.115f, 0.118f, c + 0.001f},
                new float[]{-0.046f, 0.119f, 0.122f, c + 0.003f}, new float[]{-0.062f, 0.120f, 0.123f, c + 0.004f, 0f, 0.95f},
                new float[]{-0.066f, 0.118f, 0.121f, c + 0.004f, 0f, 0.42f}, new float[]{-0.070f, 0.124f, 0.127f, c + 0.004f, 0f, 0.95f},
                new float[]{-0.078f, 0.128f, 0.131f, c + 0.005f}, new float[]{-0.092f, 0.129f, 0.132f, c + 0.005f},
                new float[]{-0.100f, 0.126f, 0.129f, c + 0.005f, 0f, 0.85f}, new float[]{-0.103f, 0.118f, 0.121f, c + 0.005f, 0f, 0.45f},
                new float[]{-0.096f, 0.085f, 0.088f, c + 0.003f, 0f, 0.18f});
        // Upper arm.
        m.loft(18, 2, 2.1f, (a, y) -> 0.006f * bell(y + 0.185f, 0.05f) * Math.max(0f, sin(a)),
                new float[]{-0.060f, 0.072f, 0.074f, c, 0f, 0.35f}, new float[]{-0.125f, 0.077f, 0.080f, c, 0f, 0.80f},
                new float[]{-0.185f, 0.078f, 0.082f, c}, new float[]{-0.240f, 0.070f, 0.074f, c},
                new float[]{-0.282f, 0.061f, 0.065f, c, 0f, 0.75f}, new float[]{-0.335f, 0.058f, 0.062f, c, 0f, 0.35f});
        // Elbow: a cup behind, a boss on the outer side.
        m.ball(c, -0.302f, -0.022f, 0.066f, 0.052f, 0.062f, 14, 8, 2.2f);
        m.ball(c + 0.066f, -0.300f, -0.002f, 0.014f, 0.047f, 0.047f, 16, 6, 2.6f);
        m.ball(c + 0.076f, -0.300f, -0.002f, 0.012f, 0.026f, 0.026f, 12, 5, 2.2f);
        // Gauntlet: flared cuff, tapering to the wrist.
        m.loft(20, 1, 2.2f, null,
                new float[]{-0.352f, 0.058f, 0.060f, c, 0f, 0.15f}, new float[]{-0.332f, 0.076f, 0.079f, c, 0f, 0.55f},
                new float[]{-0.329f, 0.084f, 0.087f, c}, new float[]{-0.334f, 0.090f, 0.093f, c}, new float[]{-0.346f, 0.092f, 0.095f, c},
                new float[]{-0.358f, 0.091f, 0.094f, c, 0f, 0.95f}, new float[]{-0.362f, 0.086f, 0.089f, c, 0f, 0.45f},
                new float[]{-0.367f, 0.087f, 0.090f, c, 0f, 0.95f}, new float[]{-0.400f, 0.083f, 0.086f, c},
                new float[]{-0.440f, 0.076f, 0.079f, c}, new float[]{-0.480f, 0.068f, 0.071f, c}, new float[]{-0.506f, 0.062f, 0.066f, c, 0f, 0.92f},
                new float[]{-0.510f, 0.059f, 0.063f, c, 0f, 0.42f}, new float[]{-0.514f, 0.064f, 0.068f, c, 0f, 0.95f},
                new float[]{-0.522f, 0.066f, 0.070f, c}, new float[]{-0.534f, 0.065f, 0.069f, c, 0f, 0.95f},
                new float[]{-0.540f, 0.060f, 0.064f, c, 0f, 0.6f}, new float[]{-0.538f, 0.042f, 0.046f, c, 0f, 0.2f});
        hand(m, c);
        return m.build();
    }

    private static void hand(MeshBuilder m, float c) {
        // Palm and the plate on the back of the hand.
        m.loft(14, 1, 2.6f, null,
                new float[]{-0.530f, 0.034f, 0.040f, c, 0f, 0.4f}, new float[]{-0.558f, 0.031f, 0.042f, c, 0f, 0.8f},
                new float[]{-0.590f, 0.030f, 0.050f, c}, new float[]{-0.622f, 0.028f, 0.053f, c}, new float[]{-0.644f, 0.022f, 0.050f, c, 0f, 0.7f},
                new float[]{-0.650f, 0.004f, 0.030f, c, 0f, 0.5f});
        m.ball(c + 0.022f, -0.592f, 0f, 0.016f, 0.042f, 0.046f, 10, 6, 2.8f);
        float[] length = {0.96f, 1.08f, 1.02f, 0.84f};
        for (int i = 0; i < 4; i++) {
            float z = 0.0385f - i * 0.0255f;
            finger(m, c + 0.008f, -0.636f, z, -1f, 0f, new float[]{0.16f, 0.62f, 1.15f}, 0.036f * length[i], 0.0140f, z * 0.16f);
            // Knuckle plate.
            m.ball(c + 0.019f, -0.634f, z, 0.0125f, 0.0135f, 0.0120f, 6, 4, 2.4f);
        }
        finger(m, c - 0.004f, -0.580f, 0.044f, -0.45f, 0.75f, new float[]{0.72f, 0.45f, 0.30f}, 0.034f, 0.0145f, 0f);
    }

    /** Three armored joints bending toward (bx, bz) by the given angles from straight down. */
    private static void finger(MeshBuilder m, float x, float y, float z, float bx, float bz, float[] bend, float len, float r, float splay) {
        float[][] path = new float[11][];
        int n = 0;
        path[n++] = new float[]{x, y, z, r * 0.92f, 0.6f};
        for (int j = 0; j < 3; j++) {
            float l = len * (1f - 0.16f * j);
            float a = bend[j];
            float dx = sin(a) * bx;
            float dy = -cos(a);
            float dz = sin(a) * bz + splay;
            float w = r * (1f - 0.12f * j);
            path[n++] = new float[]{x + dx * l * 0.30f, y + dy * l * 0.30f, z + dz * l * 0.30f, w * 1.02f, 1f};
            path[n++] = new float[]{x + dx * l * 0.82f, y + dy * l * 0.82f, z + dz * l * 0.82f, w * 0.96f, 0.95f};
            x += dx * l;
            y += dy * l;
            z += dz * l;
            if (j < 2) {
                path[n++] = new float[]{x, y, z, w * 0.80f, 0.42f};
            } else {
                path[n++] = new float[]{x, y, z, w * 0.62f, 0.95f};
                path[n++] = new float[]{x + dx * 0.005f, y + dy * 0.005f, z, w * 0.05f, 0.9f};
            }
        }
        m.tube(6, false, 0, 0f, path);
    }

    // ------------------------------------------------------------------ legs

    static Mesh leg(boolean left) {
        MeshBuilder m = new MeshBuilder().mirror(!left);
        m.surface(Surface.STEEL);
        m.loft(20, 2, 2.15f, (a, y) -> 0.004f * Math.max(0f, sin(a)) * bell(y + 0.08f, 0.10f),
                new float[]{0.080f, 0.020f, 0.022f, 0f, 0f, 0.3f}, new float[]{0.062f, 0.054f, 0.058f, 0f, 0f, 0.3f},
                new float[]{0.015f, 0.080f, 0.088f, 0f, 0f, 0.35f},
                new float[]{-0.050f, 0.095f, 0.101f, 0f, 0f, 0.65f}, new float[]{-0.110f, 0.090f, 0.097f},
                new float[]{-0.170f, 0.082f, 0.089f}, new float[]{-0.222f, 0.074f, 0.081f, 0f, 0f, 0.85f});
        // Rolled edge above the knee.
        m.loft(20, 1, 2.15f, null,
                new float[]{-0.206f, 0.070f, 0.077f, 0f, 0f, 0.4f}, new float[]{-0.208f, 0.081f, 0.088f, 0f, 0f, 0.7f}, new float[]{-0.212f, 0.085f, 0.092f},
                new float[]{-0.226f, 0.086f, 0.093f}, new float[]{-0.234f, 0.083f, 0.090f, 0f, 0f, 0.85f}, new float[]{-0.237f, 0.070f, 0.076f, 0f, 0f, 0.25f});
        // The dark joint behind the knee plate.
        m.loft(14, 1, 2f, null, new float[]{-0.225f, 0.068f, 0.072f, 0f, 0f, 0.3f}, new float[]{-0.290f, 0.066f, 0.070f, 0f, 0f, 0.42f},
                new float[]{-0.380f, 0.064f, 0.070f, 0f, 0f, 0.3f});
        knee(m);
        // Greave: calf behind, a ridge down the front.
        m.loft(24, 2, 2.1f, (a, y) -> 0.010f * bell(a - PI / 2f, 0.20f) * ramp(-0.62f, -0.54f, y) * (1f - ramp(-0.40f, -0.36f, y)),
                new float[]{-0.352f, 0.066f, 0.068f, 0f, 0f, 0.45f}, new float[]{-0.385f, 0.073f, 0.078f, 0f, -0.006f, 0.85f},
                new float[]{-0.435f, 0.074f, 0.083f, 0f, -0.012f}, new float[]{-0.500f, 0.065f, 0.073f, 0f, -0.009f},
                new float[]{-0.560f, 0.054f, 0.060f, 0f, -0.003f}, new float[]{-0.610f, 0.048f, 0.055f, 0f, 0f, 0.8f}, new float[]{-0.650f, 0.046f, 0.054f, 0f, 0.002f, 0.5f});
        // Ankle cuff with a boss on each side.
        m.loft(18, 1, 2.1f, null,
                new float[]{-0.588f, 0.048f, 0.055f, 0f, 0f, 0.4f}, new float[]{-0.590f, 0.058f, 0.065f, 0f, 0f, 0.8f}, new float[]{-0.595f, 0.061f, 0.068f},
                new float[]{-0.608f, 0.062f, 0.069f}, new float[]{-0.616f, 0.059f, 0.066f, 0f, 0f, 0.8f}, new float[]{-0.618f, 0.048f, 0.054f, 0f, 0f, 0.3f});
        for (int s = -1; s <= 1; s += 2) {
            m.ball(s * 0.058f, -0.632f, -0.004f, 0.012f, 0.036f, 0.032f, 12, 6, 2.6f);
        }
        foot(m);
        return m.build();
    }

    /** The knee plate: a shield with a pointed lower edge, a rolled rim, and side plates. */
    private static void knee(MeshBuilder m) {
        m.sheet(20, 11, (u, v, out) -> {
            float a = mix(-1.42f, 1.42f, u);
            float point = (float) Math.pow(Math.max(0f, cos(a)), 1.5);
            float top = -0.236f - 0.006f * (1f - point);
            float low = -0.338f - 0.062f * point;
            float t = curve(v, 0f, 0.02f, 0.10f, 0.30f, 0.55f, 0.80f, 0.94f, 0.99f, 1f);
            float puff = curve(v, -0.016f, 0.004f, 0.009f, 0.013f, 0.016f, 0.011f, 0.006f, 0.004f, -0.014f);
            // The rim line inside the edge.
            float inside = Math.min(Math.min(t, 1f - t) * 7f, (1.42f - Math.abs(a)) * 3.2f);
            float line = bell(inside - 0.62f, 0.22f);
            float r = 0.078f + puff - 0.0035f * line + 0.004f * bell(a, 0.20f) * bell(t - 0.55f, 0.35f);
            out[0] = sin(a) * r * 0.98f;
            out[1] = mix(top, low, t);
            out[2] = cos(a) * r * 1.12f;
            out[3] = 1f - 0.50f * line;
        }, 0f, -0.30f, 0f);
        for (int s = -1; s <= 1; s += 2) {
            float x = s * 0.080f;
            m.ball(x, -0.296f, -0.010f, 0.013f, 0.054f, 0.040f, 14, 6, 3f);
            m.ball(x + s * 0.008f, -0.296f, -0.010f, 0.012f, 0.026f, 0.022f, 10, 4, 2.2f);
        }
    }

    /** The armored shoe: overlapping plates down to a pointed toe. */
    private static void foot(MeshBuilder m) {
        float floor = -0.751f;
        m.grid(16, 32, true, (u, v, out) -> {
            float z = mix(-0.080f, 0.186f, Math.max(0f, (v - 0.03125f) / 0.96875f));
            float w = curve(v, 0.026f, 0.042f, 0.048f, 0.049f, 0.050f, 0.053f, 0.054f, 0.049f, 0.037f, 0.021f, 0.002f) * (v < 0.01f ? 0f : 1f);
            float h = curve(v, 0.100f, 0.128f, 0.140f, 0.146f, 0.128f, 0.102f, 0.082f, 0.066f, 0.050f, 0.034f, 0.012f);
            // Plates: each one steps up over the next toward the toe.
            float step = 1f;
            float shade = 1f;
            if (z > 0.035f && z < 0.150f) {
                float k = (z - 0.035f) / 0.0288f;
                float f = k - (float) Math.floor(k);
                step = 1f + 0.055f * f;
                shade = f < 0.22f ? 0.50f : 1f;
            }
            float a = u * 2f * PI;
            float c = cos(a);
            float s = sin(a);
            float up = Math.max(0f, s);
            out[0] = Math.signum(c) * (float) Math.pow(Math.abs(c), s < 0 ? 0.6 : 0.95) * w * (s < 0 ? 1f : step);
            out[1] = floor + 0.012f + (s < 0 ? 0.012f * -(float) Math.pow(-s, 0.4) : h * (float) Math.pow(up, 0.90) * step - 0.012f * up);
            out[2] = z;
            out[3] = s < 0 ? 0.5f : shade * (0.75f + 0.25f * ramp(0f, 0.35f, up));
        });
    }
}
