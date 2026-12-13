package dev.voidvisuals.render.gui;

import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;

/**
 * Anti-aliased vector primitives for the UI, all backed by the rounded-rectangle SDF shader.
 * Coordinates are floats in the current pose's units, so shapes animate smoothly at sub-pixel
 * positions and stay crisp under any scale or rotation.
 *
 * <p>A global alpha stack lets a whole page or panel fade without every widget knowing about it:
 * {@link #pushAlpha(float)} multiplies all following colors until the matching {@link #popAlpha()}.
 */
public final class Shapes {
    /** Margin added around crisp shapes so the one-pixel anti-aliasing ramp is never cut off. */
    private static final float AA_MARGIN = 1.0f;
    private static final int ALPHA_STACK_SIZE = 32;
    private static final float[] ALPHA_STACK = new float[ALPHA_STACK_SIZE];
    private static int alphaDepth;
    private static float alpha = 1f;

    private Shapes() {
    }

    public static void pushAlpha(float factor) {
        if (alphaDepth < ALPHA_STACK_SIZE) {
            ALPHA_STACK[alphaDepth] = alpha;
        }
        alphaDepth++;
        alpha *= Math.max(0f, Math.min(1f, factor));
    }

    public static void popAlpha() {
        if (alphaDepth == 0) {
            return;
        }
        alphaDepth--;
        alpha = alphaDepth < ALPHA_STACK_SIZE ? ALPHA_STACK[alphaDepth] : alpha;
    }

    /** Current global alpha multiplier in [0, 1]. */
    public static float alpha() {
        return alpha;
    }

    /** Resets the stack; called once per frame by the screen in case a widget forgot to pop. */
    public static void resetAlpha() {
        alphaDepth = 0;
        alpha = 1f;
    }

    /** Applies the global alpha to a color. */
    public static int apply(int color) {
        return alpha >= 1f ? color : ColorUtil.fade(color, alpha);
    }

    // ---------------------------------------------------------------- filled shapes

    public static void rect(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
        shape(ctx, x, y, w, h, radius, 0f, 0f, 0f, color, color, color, color);
    }

    public static void gradientV(DrawContext ctx, float x, float y, float w, float h, float radius, int top, int bottom) {
        shape(ctx, x, y, w, h, radius, 0f, 0f, 0f, top, top, bottom, bottom);
    }

    public static void gradientH(DrawContext ctx, float x, float y, float w, float h, float radius, int left, int right) {
        shape(ctx, x, y, w, h, radius, 0f, 0f, 0f, left, right, right, left);
    }

    public static void circle(DrawContext ctx, float cx, float cy, float r, int color) {
        shape(ctx, cx - r, cy - r, r * 2f, r * 2f, r, 0f, 0f, 0f, color, color, color, color);
    }

    // ---------------------------------------------------------------- strokes

    /** A border of {@code thickness} lying inside the rectangle's outline. */
    public static void outline(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, int color) {
        shape(ctx, x, y, w, h, radius, 0f, thickness, 0f, color, color, color, color);
    }

    public static void ring(DrawContext ctx, float cx, float cy, float r, float thickness, int color) {
        shape(ctx, cx - r, cy - r, r * 2f, r * 2f, r, 0f, thickness, 0f, color, color, color, color);
    }

    /** A round-capped line segment ("capsule"), used for icons and separators at any angle. */
    public static void line(DrawContext ctx, float x1, float y1, float x2, float y2, float thickness, int color) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        Matrix3x2fStack matrices = ctx.getMatrices();
        matrices.pushMatrix();
        matrices.translate((x1 + x2) * 0.5f, (y1 + y2) * 0.5f);
        matrices.rotate((float) Math.atan2(dy, dx));
        float w = length + thickness;
        rect(ctx, -w * 0.5f, -thickness * 0.5f, w, thickness, thickness * 0.5f, color);
        matrices.popMatrix();
    }

    // ---------------------------------------------------------------- soft shapes

    /**
     * A soft drop shadow: the shape blurred over {@code softness} units. The shadow is centered on
     * the given rectangle, so offset {@code y} by a few units for a "lifted" look.
     */
    public static void shadow(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int color) {
        shape(ctx, x, y, w, h, radius, softness, 0f, 0f, color, color, color, color);
    }

    // ---------------------------------------------------------------- color picker helpers

    /** A light/dark checkerboard clipped to a rounded rectangle, shown behind transparent colors. */
    public static void checker(DrawContext ctx, float x, float y, float w, float h, float radius, float cell) {
        int c = 0xFFFFFFFF;
        shape(ctx, x, y, w, h, radius, 0f, 0f, cell, c, c, c, c);
    }

    /**
     * Draws only the horizontal slice {@code [fromX, toX]} of the rounded rectangle
     * {@code (x, y, w, h)} with a left-to-right gradient. Slices placed side by side form one
     * smooth multi-stop gradient bar (the hue slider) with a single anti-aliased outline.
     */
    public static void slice(DrawContext ctx, float x, float y, float w, float h, float radius,
                             float fromX, float toX, int left, int right) {
        float halfW = w * 0.5f;
        float halfH = h * 0.5f;
        float qx0 = fromX <= x ? x - AA_MARGIN : fromX;
        float qx1 = toX >= x + w ? x + w + AA_MARGIN : toX;
        submit(ctx, qx0, y - AA_MARGIN, qx1, y + h + AA_MARGIN, x + halfW, y + halfH, halfW, halfH,
                radius, 0f, 0f, 0f, apply(left), apply(right), apply(right), apply(left));
    }

    // ---------------------------------------------------------------- core

    /** Generic shape: corner colors are top-left, top-right, bottom-right, bottom-left. */
    public static void shape(DrawContext ctx, float x, float y, float w, float h, float radius,
                             float softness, float border, float checker,
                             int tl, int tr, int br, int bl) {
        if (w <= 0f || h <= 0f) {
            return;
        }
        int ctl = apply(tl);
        int ctr = apply(tr);
        int cbr = apply(br);
        int cbl = apply(bl);
        if ((ctl | ctr | cbr | cbl) >>> 24 == 0) {
            return;
        }
        float margin = AA_MARGIN + softness;
        float halfW = w * 0.5f;
        float halfH = h * 0.5f;
        submit(ctx, x - margin, y - margin, x + w + margin, y + h + margin, x + halfW, y + halfH,
                halfW, halfH, radius, softness, border, checker, ctl, ctr, cbr, cbl);
    }

    private static void submit(DrawContext ctx, float qx0, float qy0, float qx1, float qy1,
                               float cx, float cy, float halfW, float halfH, float radius, float softness,
                               float border, float checker, int tl, int tr, int br, int bl) {
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        SdfElement element = new SdfElement(pose, qx0, qy0, qx1, qy1, cx, cy, halfW, halfH,
                Math.max(0f, radius), softness, border, checker, tl, tr, br, bl, ctx.scissorStack.peekLast());
        if (element.bounds() != null) {
            ctx.state.addSimpleElement(element);
        }
    }
}
