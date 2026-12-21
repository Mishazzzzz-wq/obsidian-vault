package dev.voidvisuals.render.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.voidvisuals.render.VVPipelines;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;
import org.jspecify.annotations.Nullable;

/**
 * One signed-distance shape queued into the vanilla GUI render state. The quad
 * ({@code x0..x1, y0..y1}) may cover only part of the shape, which lets a hue bar be drawn as
 * several gradient segments of one rounded bar. All shape parameters are in the pose's local units.
 */
final class SdfElement implements SimpleGuiElementRenderState {
    private final Matrix3x2f pose;
    private final float x0;
    private final float y0;
    private final float x1;
    private final float y1;
    private final float centerX;
    private final float centerY;
    private final int halfW4;
    private final int halfH4;
    private final int radius4;
    private final int softness4;
    private final float borderPacked;
    private final float checkerPacked;
    private final int colorTopLeft;
    private final int colorTopRight;
    private final int colorBottomRight;
    private final int colorBottomLeft;
    private final @Nullable ScreenRect scissor;
    private final @Nullable ScreenRect bounds;

    SdfElement(Matrix3x2f pose, float x0, float y0, float x1, float y1,
               float centerX, float centerY, float halfW, float halfH, float radius, float softness,
               float border, float checker, int tl, int tr, int br, int bl, @Nullable ScreenRect scissor) {
        this.pose = pose;
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.centerX = centerX;
        this.centerY = centerY;
        this.halfW4 = Math.round(halfW * 4f);
        this.halfH4 = Math.round(halfH * 4f);
        this.radius4 = Math.round(radius * 4f);
        this.softness4 = Math.round(softness * 4f);
        this.borderPacked = packByte(border);
        this.checkerPacked = packByte(checker);
        this.colorTopLeft = tl;
        this.colorTopRight = tr;
        this.colorBottomRight = br;
        this.colorBottomLeft = bl;
        this.scissor = scissor;
        int left = (int) Math.floor(x0);
        int top = (int) Math.floor(y0);
        ScreenRect local = new ScreenRect(left, top, (int) Math.ceil(x1) - left, (int) Math.ceil(y1) - top);
        ScreenRect screen = local.transformEachVertex(pose);
        this.bounds = scissor != null ? scissor.intersection(screen) : screen;
    }

    /**
     * Normal components are stored as signed bytes, truncated after multiplying by 127. Values in
     * [0, 16] are pre-biased so truncation lands on the nearest step instead of always rounding down.
     */
    private static float packByte(float value) {
        if (value <= 0f) {
            return 0f;
        }
        int step = Math.min(127, Math.round(value / 16f * 127f));
        return (step + 0.25f) / 127f;
    }

    @Override
    public void setupVertices(VertexConsumer vertices) {
        put(vertices, x0, y0, colorTopLeft);
        put(vertices, x0, y1, colorBottomLeft);
        put(vertices, x1, y1, colorBottomRight);
        put(vertices, x1, y0, colorTopRight);
    }

    private void put(VertexConsumer vertices, float x, float y, int color) {
        vertices.vertex(pose, x, y)
                .color(color)
                .texture(x - centerX, y - centerY)
                .overlay(halfW4, halfH4)
                .light(radius4, softness4)
                .normal(borderPacked, checkerPacked, 0f);
    }

    @Override
    public RenderPipeline pipeline() {
        return VVPipelines.ROUNDED_RECT;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.empty();
    }

    @Override
    public @Nullable ScreenRect scissorArea() {
        return scissor;
    }

    @Override
    public @Nullable ScreenRect bounds() {
        return bounds;
    }
}
