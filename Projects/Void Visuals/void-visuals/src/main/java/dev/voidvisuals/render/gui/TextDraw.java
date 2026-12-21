package dev.voidvisuals.render.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import org.joml.Matrix3x2fStack;

/**
 * Text drawing with the bundled Inter fonts. Positions are floats measured to the text
 * <b>baseline</b>, so different sizes line up on a shared baseline and can be centered on their
 * cap height. Positions are snapped to physical pixels to keep glyphs crisp.
 */
public final class TextDraw {
    /** Vanilla places a glyph's baseline 7 units below the y passed to drawText. */
    private static final float VANILLA_BASELINE = 7f;
    private static final String ELLIPSIS = "…";

    /** Physical pixels per local unit, maintained by the screen each frame. */
    private static float pixelScale = 2f;

    private TextDraw() {
    }

    public static void setPixelScale(float scale) {
        pixelScale = Math.max(0.5f, scale);
    }

    private static int oversample() {
        return Math.max(1, Math.min(FontStyle.MAX_OVERSAMPLE, Math.round(pixelScale)));
    }

    private static TextRenderer renderer() {
        return MinecraftClient.getInstance().textRenderer;
    }

    public static OrderedText ordered(String text, FontStyle style) {
        return OrderedText.styledForwardsVisitedString(text, style.style(oversample()));
    }

    /** Width cache per (oversample, style); measuring walks every glyph, and menus re-measure the same labels each frame. */
    @SuppressWarnings("unchecked")
    private static final java.util.HashMap<String, Float>[][] WIDTHS =
            new java.util.HashMap[FontStyle.MAX_OVERSAMPLE + 1][FontStyle.values().length];
    @SuppressWarnings("unchecked")
    private static final java.util.HashMap<String, Ellipsized>[][] ELLIPSIZED =
            new java.util.HashMap[FontStyle.MAX_OVERSAMPLE + 1][FontStyle.values().length];
    private static final int CACHE_LIMIT = 2048;

    private record Ellipsized(float maxWidth, String result) {
    }

    /** Drops cached measurements, e.g. after a font reload. */
    public static void clearCache() {
        for (java.util.HashMap<String, Float>[] row : WIDTHS) {
            java.util.Arrays.fill(row, null);
        }
        for (java.util.HashMap<String, Ellipsized>[] row : ELLIPSIZED) {
            java.util.Arrays.fill(row, null);
        }
    }

    public static float width(String text, FontStyle style) {
        if (text.isEmpty()) {
            return 0f;
        }
        int os = oversample();
        java.util.HashMap<String, Float> map = WIDTHS[os][style.ordinal()];
        if (map == null) {
            map = WIDTHS[os][style.ordinal()] = new java.util.HashMap<>();
        }
        Float cached = map.get(text);
        if (cached != null) {
            return cached;
        }
        float w = measure(text, style);
        if (map.size() >= CACHE_LIMIT) {
            map.clear();
        }
        map.put(text, w);
        return w;
    }

    private static float measure(String text, FontStyle style) {
        return renderer().getTextHandler().getWidth(ordered(text, style));
    }

    /** Baseline that visually centers capital letters on {@code centerY}. */
    public static float centerBaseline(FontStyle style, float centerY) {
        return centerY + style.capHeight() * 0.5f;
    }

    public static void draw(DrawContext ctx, String text, FontStyle style, float x, float baseline, int color) {
        int c = Shapes.apply(color);
        if (text.isEmpty() || (c >>> 24) == 0) {
            return;
        }
        Matrix3x2fStack m = ctx.getMatrices();
        float sx = snap(m.m00(), m.m10(), m.m20(), x, baseline);
        float sy = snapY(m.m01(), m.m11(), m.m21(), x, baseline);
        m.pushMatrix();
        m.translate(sx, sy - VANILLA_BASELINE);
        ctx.drawText(renderer(), ordered(text, style), 0, 0, c, false);
        m.popMatrix();
    }

    public static void drawCentered(DrawContext ctx, String text, FontStyle style, float centerX, float baseline, int color) {
        draw(ctx, text, style, centerX - width(text, style) * 0.5f, baseline, color);
    }

    public static void drawRight(DrawContext ctx, String text, FontStyle style, float rightX, float baseline, int color) {
        draw(ctx, text, style, rightX - width(text, style), baseline, color);
    }

    /** Shortens {@code text} with a trailing ellipsis until it fits in {@code maxWidth}. */
    public static String ellipsize(String text, FontStyle style, float maxWidth) {
        if (width(text, style) <= maxWidth) {
            return text;
        }
        int os = oversample();
        java.util.HashMap<String, Ellipsized> map = ELLIPSIZED[os][style.ordinal()];
        if (map == null) {
            map = ELLIPSIZED[os][style.ordinal()] = new java.util.HashMap<>();
        }
        Ellipsized cached = map.get(text);
        if (cached != null && cached.maxWidth == maxWidth) {
            return cached.result;
        }
        float ellipsis = width(ELLIPSIS, style);
        // Binary search the longest prefix that fits; prefixes are measured directly so they don't fill the cache.
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (measure(text.substring(0, mid), style) + ellipsis <= maxWidth) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        String result = text.substring(0, lo).stripTrailing() + ELLIPSIS;
        if (map.size() >= CACHE_LIMIT) {
            map.clear();
        }
        map.put(text, new Ellipsized(maxWidth, result));
        return result;
    }

    /**
     * Rounds the screen-space x of a point to the nearest physical pixel and maps it back to local
     * units. Rotated poses are left alone (snapping would distort them).
     */
    private static float snap(float m00, float m10, float m20, float x, float y) {
        if (m10 != 0f || m00 == 0f) {
            return x;
        }
        float gui = MinecraftClient.getInstance().getWindow().getScaleFactor();
        float screen = m00 * x + m10 * y + m20;
        float snapped = Math.round(screen * gui) / gui;
        return (snapped - m20 - m10 * y) / m00;
    }

    private static float snapY(float m01, float m11, float m21, float x, float y) {
        if (m01 != 0f || m11 == 0f) {
            return y;
        }
        float gui = MinecraftClient.getInstance().getWindow().getScaleFactor();
        float screen = m01 * x + m11 * y + m21;
        float snapped = Math.round(screen * gui) / gui;
        return (snapped - m21 - m01 * x) / m11;
    }
}
