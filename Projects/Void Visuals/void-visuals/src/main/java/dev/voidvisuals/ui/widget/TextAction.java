package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

/**
 * A small text action ("Edit", "Save") at the right edge of a card or row. The zone is sized from the
 * label, so it never clips at any GUI scale.
 */
public final class TextAction {
    public static final FontStyle FONT = FontStyle.SMALL_MEDIUM;
    private static final float PAD = 10f;

    private TextAction() {
    }

    /** Width of the clickable zone for this label. */
    public static float zone(String label) {
        return (float) Math.ceil(TextDraw.width(label, FONT) + PAD * 2f);
    }

    /**
     * Draws the label centered in the zone that ends at {@code right}; {@code hover} (0..1) fades in a
     * pill behind it.
     */
    public static void draw(DrawContext ctx, String label, float right, float centerY, float hover, int pill, int color) {
        float w = zone(label) - 4f;
        float cx = right - 2f - w * 0.5f;
        if (hover > 0.01f) {
            Shapes.rect(ctx, cx - w * 0.5f, centerY - 9f, w, 18f, 9f, ColorUtil.fade(pill, hover));
        }
        TextDraw.drawCentered(ctx, label, FONT, cx, TextDraw.centerBaseline(FONT, centerY), color);
    }
}
