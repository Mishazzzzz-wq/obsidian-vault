package dev.voidvisuals.cosmetic;

import dev.voidvisuals.util.ColorUtil;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix3x2f;

import java.util.Arrays;

/**
 * A {@link Sink} that projects cosmetic geometry into the menu's player preview: rotates it by the
 * preview yaw and tilt, sorts triangles back to front, and submits them as one GUI element.
 * Triangles behind the player's body plane can be culled, because the vanilla player model is
 * drawn underneath and would otherwise be painted over.
 */
public final class GuiMesh implements Sink {
    private static final int FLOATS = 10; // x1 y1 x2 y2 x3 y3 depth c1 c2 c3 (colors as float bits)

    private float[] data = new float[FLOATS * 512];
    private Integer[] order = new Integer[512];
    private int count;
    private float cx;
    private float cy;
    private float scale;
    private float cosYaw;
    private float sinYaw;
    private float cosTilt;
    private float sinTilt;
    private float cullDepth = -1e9f;
    private boolean cullBack;

    /** @param feetX screen x of the player's feet, @param feetY screen y of the feet, @param pxPerBlock scale */
    public GuiMesh begin(float feetX, float feetY, float pxPerBlock, float yaw, float tilt, float cullBehind) {
        this.cx = feetX;
        this.cy = feetY;
        this.scale = pxPerBlock;
        this.cosYaw = (float) Math.cos(yaw);
        this.sinYaw = (float) Math.sin(yaw);
        this.cosTilt = (float) Math.cos(tilt);
        this.sinTilt = (float) Math.sin(tilt);
        this.cullDepth = cullBehind;
        this.count = 0;
        this.cullBack = false;
        return this;
    }

    private float px;
    private float py;
    private float pd;

    private void project(float x, float y, float z) {
        float rx = x * cosYaw - z * sinYaw;
        float rz = x * sinYaw + z * cosYaw;
        float ry = y * cosTilt - rz * sinTilt;
        float rd = y * sinTilt + rz * cosTilt;
        px = cx + rx * scale;
        py = cy - ry * scale;
        pd = rd;
    }

    /** Triangles longer than this (blocks) are split so back-to-front sorting stays accurate. */
    private static final float SPLIT = 0.22f;

    @Override
    public void triangle(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                         int c1, int c2, int c3, boolean additive) {
        split(x1, y1, z1, x2, y2, z2, x3, y3, z3, c1, c2, c3, additive, 3);
    }

    private void split(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                       int c1, int c2, int c3, boolean additive, int depth) {
        float e1 = sq(x2 - x1, y2 - y1, z2 - z1);
        float e2 = sq(x3 - x2, y3 - y2, z3 - z2);
        float e3 = sq(x1 - x3, y1 - y3, z1 - z3);
        float longest = Math.max(e1, Math.max(e2, e3));
        if (depth <= 0 || additive || longest < SPLIT * SPLIT) {
            emit(x1, y1, z1, x2, y2, z2, x3, y3, z3, c1, c2, c3, additive);
            return;
        }
        // Halve the longest edge.
        if (longest == e1) {
            float mx = (x1 + x2) * 0.5f, my = (y1 + y2) * 0.5f, mz = (z1 + z2) * 0.5f;
            int mc = ColorUtil.lerp(c1, c2, 0.5f);
            split(x1, y1, z1, mx, my, mz, x3, y3, z3, c1, mc, c3, false, depth - 1);
            split(mx, my, mz, x2, y2, z2, x3, y3, z3, mc, c2, c3, false, depth - 1);
        } else if (longest == e2) {
            float mx = (x2 + x3) * 0.5f, my = (y2 + y3) * 0.5f, mz = (z2 + z3) * 0.5f;
            int mc = ColorUtil.lerp(c2, c3, 0.5f);
            split(x1, y1, z1, x2, y2, z2, mx, my, mz, c1, c2, mc, false, depth - 1);
            split(x1, y1, z1, mx, my, mz, x3, y3, z3, c1, mc, c3, false, depth - 1);
        } else {
            float mx = (x3 + x1) * 0.5f, my = (y3 + y1) * 0.5f, mz = (z3 + z1) * 0.5f;
            int mc = ColorUtil.lerp(c3, c1, 0.5f);
            split(x1, y1, z1, x2, y2, z2, mx, my, mz, c1, c2, mc, false, depth - 1);
            split(mx, my, mz, x2, y2, z2, x3, y3, z3, mc, c2, c3, false, depth - 1);
        }
    }

    private static float sq(float x, float y, float z) {
        return x * x + y * y + z * z;
    }

    private void emit(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                      int c1, int c2, int c3, boolean additive) {
        if (count * FLOATS + FLOATS > data.length) {
            data = Arrays.copyOf(data, data.length * 2);
        }
        int o = count * FLOATS;
        project(x1, y1, z1);
        data[o] = px;
        data[o + 1] = py;
        float depth = pd;
        project(x2, y2, z2);
        data[o + 2] = px;
        data[o + 3] = py;
        depth += pd;
        project(x3, y3, z3);
        data[o + 4] = px;
        data[o + 5] = py;
        depth += pd;
        depth /= 3f;
        if (depth < cullDepth) {
            return;
        }
        // Without a depth buffer, faces of closed shapes turned away would paint over the front.
        if (cullBack && !additive) {
            float cross = (data[o + 2] - data[o]) * (data[o + 5] - data[o + 1]) - (data[o + 3] - data[o + 1]) * (data[o + 4] - data[o]);
            if (cross > 0f) {
                return;
            }
        }
        data[o + 6] = depth;
        data[o + 7] = Float.intBitsToFloat(c1);
        data[o + 8] = Float.intBitsToFloat(c2);
        data[o + 9] = Float.intBitsToFloat(c3);
        count++;
    }

    @Override
    public void cull(boolean closed) {
        this.cullBack = closed;
    }

    @Override
    public void glow(float x, float y, float z, float size, int c) {
        int clear = c & 0x00FFFFFF;
        float s = size * 1.2f;
        // A soft diamond: bright center fading to transparent corners.
        triangle(x, y, z, x - s, y, z, x, y + s, z, c, clear, clear, true);
        triangle(x, y, z, x, y + s, z, x + s, y, z, c, clear, clear, true);
        triangle(x, y, z, x + s, y, z, x, y - s, z, c, clear, clear, true);
        triangle(x, y, z, x, y - s, z, x - s, y, z, c, clear, clear, true);
    }

    /** Sorts and submits everything collected since {@link #begin}. */
    public void submit(DrawContext ctx, int clipX0, int clipY0, int clipX1, int clipY1) {
        if (count == 0) {
            return;
        }
        if (order.length < count) {
            order = new Integer[count * 2];
        }
        for (int i = 0; i < count; i++) {
            order[i] = i;
        }
        final float[] d = data;
        Arrays.sort(order, 0, count, (a, b) -> Float.compare(d[a * FLOATS + 6], d[b * FLOATS + 6]));
        float[] sorted = new float[count * FLOATS];
        for (int i = 0; i < count; i++) {
            System.arraycopy(data, order[i] * FLOATS, sorted, i * FLOATS, FLOATS);
        }
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        ScreenRect scissor = ctx.scissorStack.peekLast();
        ScreenRect local = new ScreenRect(clipX0, clipY0, clipX1 - clipX0, clipY1 - clipY0).transformEachVertex(pose);
        ctx.state.addSimpleElement(new Element(pose, sorted, count, scissor, scissor != null ? scissor.intersection(local) : local));
    }

    private record Element(Matrix3x2f pose, float[] tris, int count, @Nullable ScreenRect scissor,
                           @Nullable ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer vertices) {
            for (int i = 0; i < count; i++) {
                int o = i * FLOATS;
                int c1 = Float.floatToRawIntBits(tris[o + 7]);
                int c2 = Float.floatToRawIntBits(tris[o + 8]);
                int c3 = Float.floatToRawIntBits(tris[o + 9]);
                vertices.vertex(pose, tris[o], tris[o + 1]).color(c1);
                vertices.vertex(pose, tris[o + 2], tris[o + 3]).color(c2);
                vertices.vertex(pose, tris[o + 4], tris[o + 5]).color(c3);
                vertices.vertex(pose, tris[o + 4], tris[o + 5]).color(c3);
            }
        }

        @Override
        public RenderPipeline pipeline() {
            return RenderPipelines.GUI;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public @Nullable ScreenRect scissorArea() {
            return scissor;
        }
    }
}
