package dev.voidvisuals.render.world;

import dev.voidvisuals.util.ColorUtil;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.shape.VoxelShape;

/**
 * Active shockwaves. Waves are spawned by the Shockwave module's triggers and by other modules
 * (totem markers, cart explosions). Fixed pool, time-based animation, depth-tested rendering.
 */
public final class Shockwaves {
    private static final int MAX = 24;
    private static final int SEGMENTS = 56;
    private static final double[] X = new double[MAX];
    private static final double[] Y = new double[MAX];
    private static final double[] Z = new double[MAX];
    private static final long[] START = new long[MAX];
    private static final float[] SCALE = new float[MAX];
    private static final ShockwaveStyle[] STYLE = new ShockwaveStyle[MAX];
    private static final float[] GROUND = new float[SEGMENTS + 1];
    private static final BlockPos.Mutable POS = new BlockPos.Mutable();
    private static int count;

    static {
        for (int i = 0; i < MAX; i++) {
            STYLE[i] = new ShockwaveStyle();
        }
    }

    private Shockwaves() {
    }

    /** Starts a wave at a point. {@code scale} multiplies the style's radius (e.g. by fall height). */
    public static void spawn(double x, double y, double z, float scale, ShockwaveStyle style) {
        int i = count < MAX ? count++ : 0;
        if (i == 0 && count == MAX) {
            // Pool full: drop the oldest (slot 0) by shifting everything down one.
            for (int j = 1; j < MAX; j++) {
                move(j, j - 1);
            }
            i = MAX - 1;
        }
        X[i] = x;
        Y[i] = y;
        Z[i] = z;
        START[i] = System.nanoTime();
        SCALE[i] = scale;
        STYLE[i].copyFrom(style);
    }

    private static void move(int from, int to) {
        X[to] = X[from];
        Y[to] = Y[from];
        Z[to] = Z[from];
        START[to] = START[from];
        SCALE[to] = SCALE[from];
        STYLE[to].copyFrom(STYLE[from]);
    }

    public static void clear() {
        count = 0;
    }

    private static float duration(int i) {
        ShockwaveStyle s = STYLE[i];
        return Math.max(0.15f, s.radius * SCALE[i] / Math.max(0.5f, s.speed)) * (s.shape == ShockwaveStyle.DOUBLE_RING ? 1.35f : 1f);
    }

    private static float progress(int i, long now) {
        return (now - START[i]) / 1.0e9f / duration(i);
    }

    /** Removes finished waves. Called every client tick. */
    public static void tick() {
        long now = System.nanoTime();
        int w = 0;
        for (int i = 0; i < count; i++) {
            if (progress(i, now) < 1f) {
                if (w != i) {
                    move(i, w);
                }
                w++;
            }
        }
        count = w;
    }

    /**
     * Fills up to four ripple rings (camera-relative center + radius, then thickness + strength) for
     * the post-processing pass. Returns how many were written.
     */
    public static int collectRipples(float[] rings, float[] params, double camX, double camY, double camZ) {
        long now = System.nanoTime();
        int n = 0;
        for (int i = count - 1; i >= 0 && n < 4; i--) {
            ShockwaveStyle s = STYLE[i];
            if (s.ripple <= 0f) {
                continue;
            }
            float p = progress(i, now);
            if (p >= 1f) {
                continue;
            }
            rings[n * 4] = (float) (X[i] - camX);
            rings[n * 4 + 1] = (float) (Y[i] - camY);
            rings[n * 4 + 2] = (float) (Z[i] - camZ);
            rings[n * 4 + 3] = radiusAt(i, p);
            params[n * 4] = Math.max(0.3f, s.thickness * 2.5f);
            params[n * 4 + 1] = s.ripple * 0.012f * (1f - p);
            params[n * 4 + 2] = 0f;
            params[n * 4 + 3] = 0f;
            n++;
        }
        return n;
    }

    public static boolean hasRipples() {
        for (int i = 0; i < count; i++) {
            if (STYLE[i].ripple > 0f) {
                return true;
            }
        }
        return false;
    }

    private static float radiusAt(int i, float p) {
        float eased = 1f - (1f - p) * (1f - p) * (1f - p);
        return STYLE[i].radius * SCALE[i] * eased;
    }

    private static int colorAt(int i, float p, float alpha, float hueOffset) {
        ShockwaveStyle s = STYLE[i];
        int c = s.rainbow ? ColorUtil.rainbow(1.5f, p * 0.6f + hueOffset) : ColorUtil.lerp(s.colorStart, s.colorEnd, p);
        int baseAlpha = s.rainbow ? ColorUtil.alpha(s.colorStart) : ColorUtil.alpha(c);
        return ColorUtil.withAlpha(c, Math.round(baseAlpha * MathHelper.clamp(alpha, 0f, 1f)));
    }

    public static void render(WorldDraw draw) {
        if (count == 0) {
            return;
        }
        long now = System.nanoTime();
        VertexConsumer vc = draw.color();
        for (int i = 0; i < count; i++) {
            float p = progress(i, now);
            if (p < 0f || p >= 1f) {
                continue;
            }
            renderWave(draw, vc, i, p, false);
        }
        VertexConsumer add = draw.additive();
        for (int i = 0; i < count; i++) {
            float p = progress(i, now);
            if (p < 0f || p >= 1f || !STYLE[i].glow) {
                continue;
            }
            renderWave(draw, add, i, p, true);
        }
    }

    private static void renderWave(WorldDraw draw, VertexConsumer vc, int i, float p, boolean glowPass) {
        ShockwaveStyle s = STYLE[i];
        float alpha = (float) Math.pow(1f - p, s.fadeCurve) * (glowPass ? 0.35f : 1f);
        float thickness = s.thickness * (glowPass ? 2.5f : 1f);
        float r = radiusAt(i, p);
        switch (s.shape) {
            case ShockwaveStyle.SPHERE -> sphere(draw, vc, i, r, colorAt(i, p, alpha, 0f));
            case ShockwaveStyle.DISK -> groundBand(draw, vc, i, 0f, r, colorAt(i, p, alpha * 0.15f, 0f), colorAt(i, p, alpha, 0.1f));
            case ShockwaveStyle.DOUBLE_RING -> {
                softRing(draw, vc, i, r, thickness, colorAt(i, p, 0f, 0f), colorAt(i, p, alpha, 0f));
                float p2 = MathHelper.clamp((p - 0.18f) / 0.82f, 0f, 1f);
                if (p2 > 0f) {
                    float a2 = (float) Math.pow(1f - p2, s.fadeCurve) * (glowPass ? 0.35f : 1f);
                    softRing(draw, vc, i, radiusAt(i, p2) * 0.72f, thickness, colorAt(i, p2, 0f, 0.3f), colorAt(i, p2, a2, 0.3f));
                }
            }
            default -> softRing(draw, vc, i, r, thickness, colorAt(i, p, 0f, 0f), colorAt(i, p, alpha, 0f));
        }
    }

    /** A ring that is brightest along its middle and fades to clear on both edges. */
    private static void softRing(WorldDraw draw, VertexConsumer vc, int i, float radius, float thickness, int edgeColor, int midColor) {
        float half = thickness * 0.5f;
        groundBand(draw, vc, i, Math.max(0f, radius - half), radius, edgeColor, midColor);
        groundBand(draw, vc, i, radius, radius + half, midColor, edgeColor);
    }

    /** A band between two radii, following the ground height when the style asks for it. */
    private static void groundBand(WorldDraw draw, VertexConsumer vc, int i, float r0, float r1, int c0, int c1) {
        ShockwaveStyle s = STYLE[i];
        double cx = X[i];
        double cy = Y[i] + 0.03;
        double cz = Z[i];
        double step = Math.PI * 2 / SEGMENTS;
        if (s.followGround) {
            float mid = (r0 + r1) * 0.5f;
            for (int k = 0; k <= SEGMENTS; k++) {
                double a = k * step;
                GROUND[k] = groundY(cx + Math.cos(a) * mid, Y[i], cz + Math.sin(a) * mid);
            }
        }
        for (int k = 0; k < SEGMENTS; k++) {
            double a0 = k * step;
            double a1 = a0 + step;
            double y0 = s.followGround ? GROUND[k] : cy;
            double y1 = s.followGround ? GROUND[k + 1] : cy;
            float cos0 = (float) Math.cos(a0);
            float sin0 = (float) Math.sin(a0);
            float cos1 = (float) Math.cos(a1);
            float sin1 = (float) Math.sin(a1);
            draw.quad(vc,
                    cx + cos0 * r0, y0, cz + sin0 * r0,
                    cx + cos0 * r1, y0, cz + sin0 * r1,
                    cx + cos1 * r1, y1, cz + sin1 * r1,
                    cx + cos1 * r0, y1, cz + sin1 * r0,
                    c0, c1, c1, c0);
        }
    }

    /** Top of the first solid block below (x, y + 1.5, z), searching four blocks down. */
    private static float groundY(double x, double y, double z) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return (float) y + 0.03f;
        }
        int bx = MathHelper.floor(x);
        int bz = MathHelper.floor(z);
        int top = MathHelper.floor(y + 1.5);
        for (int by = top; by >= top - 5; by--) {
            POS.set(bx, by, bz);
            BlockState state = world.getBlockState(POS);
            if (state.isAir()) {
                continue;
            }
            VoxelShape shape = state.getCollisionShape(world, POS);
            if (!shape.isEmpty()) {
                return (float) (by + shape.getMax(Direction.Axis.Y)) + 0.03f;
            }
        }
        return (float) y + 0.03f;
    }

    private static void sphere(WorldDraw draw, VertexConsumer vc, int i, float r, int color) {
        final int stacks = 10;
        final int slices = 20;
        double cx = X[i];
        double cy = Y[i];
        double cz = Z[i];
        double camX = draw.cameraX();
        double camY = draw.cameraY();
        double camZ = draw.cameraZ();
        for (int a = 0; a < stacks; a++) {
            double t0 = Math.PI * a / stacks;
            double t1 = Math.PI * (a + 1) / stacks;
            for (int b = 0; b < slices; b++) {
                double p0 = Math.PI * 2 * b / slices;
                double p1 = Math.PI * 2 * (b + 1) / slices;
                double nx0 = Math.sin(t0) * Math.cos(p0);
                double ny0 = Math.cos(t0);
                double nz0 = Math.sin(t0) * Math.sin(p0);
                double nx1 = Math.sin(t1) * Math.cos(p0);
                double ny1 = Math.cos(t1);
                double nz1 = Math.sin(t1) * Math.sin(p0);
                double nx2 = Math.sin(t1) * Math.cos(p1);
                double ny2 = Math.cos(t1);
                double nz2 = Math.sin(t1) * Math.sin(p1);
                double nx3 = Math.sin(t0) * Math.cos(p1);
                double ny3 = Math.cos(t0);
                double nz3 = Math.sin(t0) * Math.sin(p1);
                draw.quad(vc,
                        cx + nx0 * r, cy + ny0 * r, cz + nz0 * r,
                        cx + nx1 * r, cy + ny1 * r, cz + nz1 * r,
                        cx + nx2 * r, cy + ny2 * r, cz + nz2 * r,
                        cx + nx3 * r, cy + ny3 * r, cz + nz3 * r,
                        rim(color, nx0, ny0, nz0, cx + nx0 * r - camX, cy + ny0 * r - camY, cz + nz0 * r - camZ),
                        rim(color, nx1, ny1, nz1, cx + nx1 * r - camX, cy + ny1 * r - camY, cz + nz1 * r - camZ),
                        rim(color, nx2, ny2, nz2, cx + nx2 * r - camX, cy + ny2 * r - camY, cz + nz2 * r - camZ),
                        rim(color, nx3, ny3, nz3, cx + nx3 * r - camX, cy + ny3 * r - camY, cz + nz3 * r - camZ));
            }
        }
    }

    /** Fresnel-style alpha: the shell is clearest facing the camera and brightest at its rim. */
    private static int rim(int color, double nx, double ny, double nz, double vx, double vy, double vz) {
        double len = Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (len < 1e-6) {
            return color;
        }
        double facing = Math.abs((nx * vx + ny * vy + nz * vz) / len);
        float k = (float) (0.15 + 0.85 * Math.pow(1.0 - facing, 2.0));
        return ColorUtil.fade(color, k);
    }
}
