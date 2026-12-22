package dev.voidvisuals.cosmetic;

import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.render.VVLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * A {@link Sink} that records pose-space geometry while a feature renderer runs, then replays it in
 * the render queue's deferred callbacks (one per layer) through the part's matrix. Recorders are
 * pooled: one goes back to the pool once all of its callbacks have run.
 */
public final class Recorder implements Sink {
    private static final ArrayDeque<Recorder> POOL = new ArrayDeque<>();
    private static final Matrix3f INV = new Matrix3f();
    private static final Vector3f R = new Vector3f();
    private static final Vector3f U = new Vector3f();

    private final Layer color = new Layer(13);
    private final Layer additive = new Layer(13);
    /** Glow sprites: x y z size color(as float bits). */
    private final Layer glow = new Layer(5);
    private boolean gui;
    private int pending;
    /** True while every solid-layer color so far is fully opaque. */
    private boolean opaque;

    private static final class Layer {
        final int stride;
        float[] data = new float[13 * 64];
        int count;

        Layer(int stride) {
            this.stride = stride;
        }

        float[] add() {
            if ((count + 1) * stride > data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            count++;
            return data;
        }
    }

    private Recorder() {
    }

    /** A fresh recorder; {@code gui} picks screen-facing (menu) or camera-facing (world) glows. */
    public static Recorder obtain() {
        Recorder r = POOL.poll();
        if (r == null) {
            r = new Recorder();
        }
        r.color.count = 0;
        r.additive.count = 0;
        r.glow.count = 0;
        r.pending = 0;
        r.opaque = true;
        r.gui = !FrameState.worldFrame;
        return r;
    }

    @Override
    public void triangle(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                         int c1, int c2, int c3, boolean add) {
        Layer l = add ? additive : color;
        if (!add && (c1 & c2 & c3) >>> 24 != 0xFF) {
            opaque = false;
        }
        float[] d = l.add();
        int o = (l.count - 1) * 13;
        d[o] = x1;
        d[o + 1] = y1;
        d[o + 2] = z1;
        d[o + 3] = x2;
        d[o + 4] = y2;
        d[o + 5] = z2;
        d[o + 6] = x3;
        d[o + 7] = y3;
        d[o + 8] = z3;
        d[o + 9] = Float.intBitsToFloat(c1);
        d[o + 10] = Float.intBitsToFloat(c2);
        d[o + 11] = Float.intBitsToFloat(c3);
    }

    @Override
    public void glow(float x, float y, float z, float size, int c) {
        float[] d = glow.add();
        int o = (glow.count - 1) * 5;
        d[o] = x;
        d[o + 1] = y;
        d[o + 2] = z;
        d[o + 3] = size;
        d[o + 4] = Float.intBitsToFloat(c);
    }

    /**
     * Hands the recorded geometry to the queue under the current matrix. The recorder must not be
     * used again by the caller afterwards.
     */
    public void submit(OrderedRenderCommandQueue queue, MatrixStack matrices) {
        pending = (color.count > 0 ? 1 : 0) + (additive.count > 0 ? 1 : 0) + (glow.count > 0 ? 1 : 0);
        if (pending == 0) {
            POOL.push(this);
            return;
        }
        if (color.count > 0) {
            queue.submitCustom(matrices, opaque ? VVLayers.COSMETIC_SOLID : VVLayers.COSMETIC, (entry, vc) -> emitTriangles(color, entry.getPositionMatrix(), vc));
        }
        // The menu preview renders into a transparent buffer, where additive blending would darken
        // the menu behind it: there, additive parts and glows blend normally.
        if (additive.count > 0) {
            queue.submitCustom(matrices, gui ? VVLayers.COSMETIC : VVLayers.COLOR_ADDITIVE,
                    (entry, vc) -> emitTriangles(additive, entry.getPositionMatrix(), vc));
        }
        if (glow.count > 0) {
            queue.submitCustom(matrices, gui ? VVLayers.GUI_GLOW : VVLayers.GLOW, (entry, vc) -> emitGlows(entry.getPositionMatrix(), vc));
        }
    }

    private void done() {
        if (--pending <= 0) {
            POOL.push(this);
        }
    }

    private void emitTriangles(Layer l, Matrix4f m, VertexConsumer vc) {
        float[] d = l.data;
        for (int i = 0, o = 0; i < l.count; i++, o += 13) {
            int c3 = Float.floatToRawIntBits(d[o + 11]);
            vc.vertex(m, d[o], d[o + 1], d[o + 2]).color(Float.floatToRawIntBits(d[o + 9]));
            vc.vertex(m, d[o + 3], d[o + 4], d[o + 5]).color(Float.floatToRawIntBits(d[o + 10]));
            vc.vertex(m, d[o + 6], d[o + 7], d[o + 8]).color(c3);
            // The layer draws quads. Two triangles that share an edge go out as one; a lone one repeats its corner.
            if (i + 1 < l.count && joins(d, o, o + 13)) {
                i++;
                o += 13;
                vc.vertex(m, d[o + 6], d[o + 7], d[o + 8]).color(Float.floatToRawIntBits(d[o + 11]));
            } else {
                vc.vertex(m, d[o + 6], d[o + 7], d[o + 8]).color(c3);
            }
        }
        done();
    }

    /** Whether triangles (a b c) and (a c d) follow each other, with the same colors at a and c. */
    private static boolean joins(float[] d, int o, int n) {
        return d[o] == d[n] && d[o + 1] == d[n + 1] && d[o + 2] == d[n + 2]
                && d[o + 6] == d[n + 3] && d[o + 7] == d[n + 4] && d[o + 8] == d[n + 5]
                && Float.floatToRawIntBits(d[o + 9]) == Float.floatToRawIntBits(d[n + 9])
                && Float.floatToRawIntBits(d[o + 11]) == Float.floatToRawIntBits(d[n + 10]);
    }

    private void emitGlows(Matrix4f m, VertexConsumer vc) {
        // Camera-facing in local space: the screen axes (menu) or the camera's world axes (world),
        // brought back through the part's rotation and scale, then normalized to local units.
        m.get3x3(INV).invert();
        if (gui) {
            R.set(1, 0, 0);
            U.set(0, 1, 0);
        } else {
            R.set(FrameState.RIGHT);
            U.set(FrameState.UP);
        }
        INV.transform(R).normalize();
        INV.transform(U).normalize();
        float[] d = glow.data;
        for (int i = 0, o = 0; i < glow.count; i++, o += 5) {
            float x = d[o];
            float y = d[o + 1];
            float z = d[o + 2];
            float s = d[o + 3];
            int c = Float.floatToRawIntBits(d[o + 4]);
            float rx = R.x * s, ry = R.y * s, rz = R.z * s;
            float ux = U.x * s, uy = U.y * s, uz = U.z * s;
            vc.vertex(m, x - rx - ux, y - ry - uy, z - rz - uz).texture(0, 1).color(c);
            vc.vertex(m, x + rx - ux, y + ry - uy, z + rz - uz).texture(1, 1).color(c);
            vc.vertex(m, x + rx + ux, y + ry + uy, z + rz + uz).texture(1, 0).color(c);
            vc.vertex(m, x - rx + ux, y - ry + uy, z - rz + uz).texture(0, 0).color(c);
        }
        done();
    }
}
