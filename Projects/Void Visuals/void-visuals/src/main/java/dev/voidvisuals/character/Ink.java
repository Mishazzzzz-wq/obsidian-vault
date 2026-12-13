package dev.voidvisuals.character;

import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.util.ColorUtil;

/**
 * Switches the brush's working color between a character's palette entries while it draws.
 * The renderer hands each character a scratch copy of its style, so changing it here never
 * touches the saved settings.
 */
public final class Ink {
    private static int primary;
    private static int secondary;
    private static int accent;

    private Ink() {
    }

    /** Remembers the palette for this draw (call before a character draws). */
    public static void capture(int p, int s, int a) {
        primary = p;
        secondary = s;
        accent = a;
    }

    public static void p(Brush b) {
        b.style().primary = primary;
    }

    public static void s(Brush b) {
        b.style().primary = secondary;
    }

    public static void a(Brush b) {
        b.style().primary = accent;
    }

    /** Primary darkened, for trims and joints. */
    public static void dark(Brush b) {
        b.style().primary = ColorUtil.lerp(primary, 0xFF000000, 0.45f);
    }

    /** Secondary darkened. */
    public static void darkS(Brush b) {
        b.style().primary = ColorUtil.lerp(secondary, 0xFF000000, 0.45f);
    }

    /** A fixed color that ignores the palette (eyes, pupils). */
    public static void fixed(Brush b, int color) {
        b.style().primary = color;
    }

    public static int accent() {
        return accent;
    }
}
