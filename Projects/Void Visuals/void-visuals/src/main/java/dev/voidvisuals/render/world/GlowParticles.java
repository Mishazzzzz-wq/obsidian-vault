package dev.voidvisuals.render.world;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;

/**
 * A fixed-size pool of soft glowing particles for hit bursts, totem pops and explosions. These are
 * not vanilla particles: nothing is added to the particle manager and nothing is networked.
 * Structure-of-arrays storage, so ticking and drawing never allocate.
 */
public final class GlowParticles {
    private static final int MAX = 768;
    private static final double[] X = new double[MAX];
    private static final double[] Y = new double[MAX];
    private static final double[] Z = new double[MAX];
    private static final double[] PX = new double[MAX];
    private static final double[] PY = new double[MAX];
    private static final double[] PZ = new double[MAX];
    private static final float[] VX = new float[MAX];
    private static final float[] VY = new float[MAX];
    private static final float[] VZ = new float[MAX];
    private static final float[] AGE = new float[MAX];
    private static final float[] LIFE = new float[MAX];
    private static final float[] SIZE = new float[MAX];
    private static final float[] GRAVITY = new float[MAX];
    private static final int[] COLOR = new int[MAX];
    private static int count;

    private GlowParticles() {
    }

    /** Adds one particle; when the pool is full the oldest slot is reused. Life is in ticks. */
    private static float densityCarry;

    public static void spawn(double x, double y, double z, float vx, float vy, float vz, float life, float size, int color, float gravity) {
        // Particle Density / Potato Mode: keep an even share of spawns.
        float share = dev.voidvisuals.VoidVisuals.config() == null ? 1f : dev.voidvisuals.VoidVisuals.config().ui().particleShare();
        if (share < 1f) {
            densityCarry += share;
            if (densityCarry < 1f) {
                return;
            }
            densityCarry -= 1f;
        }
        int i;
        if (count < MAX) {
            i = count++;
        } else {
            i = oldest();
        }
        X[i] = x;
        Y[i] = y;
        Z[i] = z;
        PX[i] = x;
        PY[i] = y;
        PZ[i] = z;
        VX[i] = vx;
        VY[i] = vy;
        VZ[i] = vz;
        AGE[i] = 0f;
        LIFE[i] = Math.max(1f, life);
        SIZE[i] = size;
        GRAVITY[i] = gravity;
        COLOR[i] = color;
    }

    /** Sprays {@code amount} particles in a sphere around a point. */
    public static void burst(double x, double y, double z, int amount, float speed, float life, float size, int color, float gravity) {
        for (int n = 0; n < amount; n++) {
            float theta = (float) (Math.random() * Math.PI * 2);
            float phi = (float) Math.acos(Math.random() * 2 - 1);
            float s = speed * (0.4f + (float) Math.random() * 0.6f);
            float vx = MathHelper.sin(phi) * MathHelper.cos(theta) * s;
            float vy = MathHelper.cos(phi) * s;
            float vz = MathHelper.sin(phi) * MathHelper.sin(theta) * s;
            spawn(x, y, z, vx, vy, vz, life * (0.7f + (float) Math.random() * 0.6f), size, color, gravity);
        }
    }

    private static int oldest() {
        int best = 0;
        float bestRatio = -1f;
        for (int i = 0; i < count; i++) {
            float r = AGE[i] / LIFE[i];
            if (r > bestRatio) {
                bestRatio = r;
                best = i;
            }
        }
        return best;
    }

    public static void clear() {
        count = 0;
    }

    /** Client tick: integrate motion and retire expired particles (swap-remove). */
    public static void tick() {
        for (int i = 0; i < count; i++) {
            AGE[i] += 1f;
            if (AGE[i] >= LIFE[i]) {
                int last = --count;
                copy(last, i);
                i--;
                continue;
            }
            PX[i] = X[i];
            PY[i] = Y[i];
            PZ[i] = Z[i];
            X[i] += VX[i];
            Y[i] += VY[i];
            Z[i] += VZ[i];
            VX[i] *= 0.9f;
            VY[i] = VY[i] * 0.9f - GRAVITY[i];
            VZ[i] *= 0.9f;
        }
    }

    private static void copy(int from, int to) {
        X[to] = X[from];
        Y[to] = Y[from];
        Z[to] = Z[from];
        PX[to] = PX[from];
        PY[to] = PY[from];
        PZ[to] = PZ[from];
        VX[to] = VX[from];
        VY[to] = VY[from];
        VZ[to] = VZ[from];
        AGE[to] = AGE[from];
        LIFE[to] = LIFE[from];
        SIZE[to] = SIZE[from];
        GRAVITY[to] = GRAVITY[from];
        COLOR[to] = COLOR[from];
    }

    public static void render(WorldDraw draw) {
        if (count == 0) {
            return;
        }
        float td = draw.tickDelta();
        VertexConsumer vc = draw.glow();
        for (int i = 0; i < count; i++) {
            float t = (AGE[i] + td) / LIFE[i];
            float fade = t < 0.15f ? t / 0.15f : 1f - (t - 0.15f) / 0.85f;
            int a = Math.round(((COLOR[i] >>> 24) & 0xFF) * MathHelper.clamp(fade, 0f, 1f));
            if (a <= 1) {
                continue;
            }
            double x = MathHelper.lerp(td, PX[i], X[i]);
            double y = MathHelper.lerp(td, PY[i], Y[i]);
            double z = MathHelper.lerp(td, PZ[i], Z[i]);
            draw.sprite(vc, x, y, z, SIZE[i] * (1f - t * 0.4f), (a << 24) | (COLOR[i] & 0xFFFFFF));
        }
    }
}
