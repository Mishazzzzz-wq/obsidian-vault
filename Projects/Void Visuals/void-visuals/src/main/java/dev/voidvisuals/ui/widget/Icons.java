package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

/**
 * Small vector icons built from SDF primitives (capsules, circles, rings), so they scale cleanly.
 * Every icon is drawn centered on (cx, cy) inside a box of roughly {@code size} units.
 */
public final class Icons {
    private Icons() {
    }

    public static void chevronLeft(DrawContext ctx, float cx, float cy, float size, float stroke, int color) {
        float h = size * 0.5f;
        float w = size * 0.28f;
        Shapes.line(ctx, cx + w, cy - h, cx - w, cy, stroke, color);
        Shapes.line(ctx, cx - w, cy, cx + w, cy + h, stroke, color);
    }

    public static void chevronRight(DrawContext ctx, float cx, float cy, float size, float stroke, int color) {
        float h = size * 0.5f;
        float w = size * 0.28f;
        Shapes.line(ctx, cx - w, cy - h, cx + w, cy, stroke, color);
        Shapes.line(ctx, cx + w, cy, cx - w, cy + h, stroke, color);
    }

    public static void search(DrawContext ctx, float cx, float cy, float size, int color) {
        float r = size * 0.32f;
        float ox = cx - size * 0.08f;
        float oy = cy - size * 0.08f;
        Shapes.ring(ctx, ox, oy, r, Math.max(1.2f, size * 0.12f), color);
        float d = r * 0.72f;
        Shapes.line(ctx, ox + d, oy + d, cx + size * 0.42f, cy + size * 0.42f, Math.max(1.3f, size * 0.13f), color);
    }

    /** Circular arrow used on "Reset to default". */
    public static void reset(DrawContext ctx, float cx, float cy, float size, int color) {
        float r = size * 0.36f;
        float stroke = Math.max(1.2f, size * 0.12f);
        // A ring with a gap: draw the ring, then the arrow head where the gap would start.
        Shapes.ring(ctx, cx, cy, r, stroke, color);
        float ax = cx + r;
        float ay = cy - r * 0.15f;
        Shapes.line(ctx, ax, ay, ax - size * 0.18f, ay - size * 0.14f, stroke, color);
        Shapes.line(ctx, ax, ay, ax + size * 0.16f, ay - size * 0.16f, stroke, color);
    }

    /** Visuals tile: an eye. */
    public static void eye(DrawContext ctx, float cx, float cy, float size, int color) {
        float w = size;
        float h = size * 0.62f;
        Shapes.outline(ctx, cx - w * 0.5f, cy - h * 0.5f, w, h, h * 0.5f, Math.max(1.3f, size * 0.09f), color);
        Shapes.circle(ctx, cx, cy, size * 0.17f, color);
    }

    /** PvP tile: a sword pointing up-right. */
    public static void sword(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float stroke = Math.max(1.4f, size * 0.12f);
        Shapes.line(ctx, cx - s * 0.35f, cy + s * 0.35f, cx + s * 0.85f, cy - s * 0.85f, stroke, color);
        Shapes.line(ctx, cx - s * 0.75f, cy - s * 0.05f, cx + s * 0.05f, cy + s * 0.75f, stroke, color);
        Shapes.line(ctx, cx - s * 0.45f, cy + s * 0.45f, cx - s * 0.8f, cy + s * 0.8f, stroke * 1.15f, color);
    }

    /** Configs tile: three sliders. */
    public static void sliders(DrawContext ctx, float cx, float cy, float size, int color) {
        float w = size * 0.9f;
        float stroke = Math.max(1.2f, size * 0.09f);
        float[] knobs = {0.3f, 0.7f, 0.45f};
        for (int i = 0; i < 3; i++) {
            float ly = cy + (i - 1) * size * 0.32f;
            Shapes.line(ctx, cx - w * 0.5f, ly, cx + w * 0.5f, ly, stroke, color);
            Shapes.circle(ctx, cx - w * 0.5f + w * knobs[i], ly, size * 0.13f, color);
        }
    }

    /** Settings tile: a gear. */
    public static void gear(DrawContext ctx, float cx, float cy, float size, int color) {
        float r = size * 0.3f;
        Shapes.ring(ctx, cx, cy, r, size * 0.14f, color);
        Matrix3x2fStack m = ctx.getMatrices();
        float tooth = size * 0.16f;
        for (int i = 0; i < 8; i++) {
            m.pushMatrix();
            m.translate(cx, cy);
            m.rotate((float) (i * Math.PI / 4.0));
            Shapes.rect(ctx, r - tooth * 0.2f, -tooth * 0.5f, tooth * 1.1f, tooth, tooth * 0.3f, color);
            m.popMatrix();
        }
    }

    public static void check(DrawContext ctx, float cx, float cy, float size, float stroke, int color) {
        Shapes.line(ctx, cx - size * 0.4f, cy, cx - size * 0.1f, cy + size * 0.3f, stroke, color);
        Shapes.line(ctx, cx - size * 0.1f, cy + size * 0.3f, cx + size * 0.42f, cy - size * 0.32f, stroke, color);
    }

    public static void plus(DrawContext ctx, float cx, float cy, float size, float stroke, int color) {
        Shapes.line(ctx, cx - size * 0.5f, cy, cx + size * 0.5f, cy, stroke, color);
        Shapes.line(ctx, cx, cy - size * 0.5f, cx, cy + size * 0.5f, stroke, color);
    }

    /** Common signature of the single-color icons, so pages and cards can store one. */
    @FunctionalInterface
    public interface Painter {
        void paint(DrawContext ctx, float cx, float cy, float size, int color);
    }

    private static float stroke(float size) {
        return Math.max(1.2f, size * 0.1f);
    }

    /** Home: a house outline. */
    public static void home(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float st = stroke(size);
        Shapes.line(ctx, cx - s * 0.95f, cy - s * 0.05f, cx, cy - s * 0.9f, st, color);
        Shapes.line(ctx, cx, cy - s * 0.9f, cx + s * 0.95f, cy - s * 0.05f, st, color);
        Shapes.outline(ctx, cx - s * 0.62f, cy - s * 0.2f, s * 1.24f, s * 1.05f, s * 0.12f, st, color);
    }

    /** Cosmetics: a T-shirt. */
    public static void shirt(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float st = stroke(size);
        Shapes.outline(ctx, cx - s * 0.5f, cy - s * 0.55f, s, s * 1.4f, s * 0.12f, st, color);
        Shapes.line(ctx, cx - s * 0.5f, cy - s * 0.55f, cx - s * 0.95f, cy - s * 0.1f, st, color);
        Shapes.line(ctx, cx + s * 0.5f, cy - s * 0.55f, cx + s * 0.95f, cy - s * 0.1f, st, color);
        Shapes.circle(ctx, cx, cy - s * 0.55f, s * 0.18f, color);
    }

    /** Packs: two stacked squares. */
    public static void layers(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float st = stroke(size);
        Shapes.outline(ctx, cx - s * 0.85f, cy - s * 0.85f, s * 1.2f, s * 1.2f, s * 0.2f, st, color);
        Shapes.rect(ctx, cx - s * 0.35f, cy - s * 0.35f, s * 1.2f, s * 1.2f, s * 0.2f, color);
    }

    /** Nameswitch: a person silhouette. */
    public static void user(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        Shapes.ring(ctx, cx, cy - s * 0.38f, s * 0.36f, stroke(size), color);
        Shapes.outline(ctx, cx - s * 0.8f, cy + s * 0.15f, s * 1.6f, s * 0.85f, s * 0.42f, stroke(size), color);
    }

    /** A standing figure: square head, body, arms and legs (Characters). */
    public static void figure(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float st = stroke(size);
        Shapes.outline(ctx, cx - s * 0.3f, cy - s, s * 0.6f, s * 0.6f, s * 0.12f, st, color);
        Shapes.line(ctx, cx, cy - s * 0.4f, cx, cy + s * 0.3f, st, color);
        Shapes.line(ctx, cx - s * 0.6f, cy - s * 0.15f, cx + s * 0.6f, cy - s * 0.15f, st, color);
        Shapes.line(ctx, cx, cy + s * 0.3f, cx - s * 0.4f, cy + s, st, color);
        Shapes.line(ctx, cx, cy + s * 0.3f, cx + s * 0.4f, cy + s, st, color);
    }

    /** A four-point sparkle. */
    public static void sparkle(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float st = stroke(size) * 1.2f;
        Shapes.line(ctx, cx, cy - s, cx, cy + s, st, color);
        Shapes.line(ctx, cx - s, cy, cx + s, cy, st, color);
        Shapes.circle(ctx, cx, cy, s * 0.28f, color);
    }

    public static void sun(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        Shapes.circle(ctx, cx, cy, s * 0.42f, color);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            float c = (float) Math.cos(a);
            float n = (float) Math.sin(a);
            Shapes.line(ctx, cx + c * s * 0.65f, cy + n * s * 0.65f, cx + c * s * 0.95f, cy + n * s * 0.95f, stroke(size), color);
        }
    }

    public static void cloud(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        Shapes.circle(ctx, cx - s * 0.35f, cy + s * 0.1f, s * 0.42f, color);
        Shapes.circle(ctx, cx + s * 0.15f, cy - s * 0.15f, s * 0.52f, color);
        Shapes.rect(ctx, cx - s * 0.85f, cy + s * 0.05f, s * 1.75f, s * 0.48f, s * 0.24f, color);
    }

    public static void drop(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        Shapes.circle(ctx, cx, cy + s * 0.25f, s * 0.55f, color);
        Shapes.line(ctx, cx - s * 0.45f, cy + s * 0.05f, cx, cy - s * 0.9f, stroke(size) * 1.5f, color);
        Shapes.line(ctx, cx + s * 0.45f, cy + s * 0.05f, cx, cy - s * 0.9f, stroke(size) * 1.5f, color);
    }

    public static void cube(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float st = stroke(size);
        Shapes.outline(ctx, cx - s * 0.75f, cy - s * 0.45f, s * 1.2f, s * 1.2f, s * 0.1f, st, color);
        Shapes.line(ctx, cx - s * 0.75f, cy - s * 0.45f, cx - s * 0.35f, cy - s * 0.85f, st, color);
        Shapes.line(ctx, cx + s * 0.45f, cy - s * 0.45f, cx + s * 0.85f, cy - s * 0.85f, st, color);
        Shapes.line(ctx, cx - s * 0.35f, cy - s * 0.85f, cx + s * 0.85f, cy - s * 0.85f, st, color);
        Shapes.line(ctx, cx + s * 0.85f, cy - s * 0.85f, cx + s * 0.85f, cy + s * 0.35f, st, color);
        Shapes.line(ctx, cx + s * 0.85f, cy + s * 0.35f, cx + s * 0.45f, cy + s * 0.75f, st, color);
    }

    public static void crosshair(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        float st = stroke(size);
        Shapes.ring(ctx, cx, cy, s * 0.55f, st, color);
        Shapes.line(ctx, cx, cy - s, cx, cy - s * 0.3f, st, color);
        Shapes.line(ctx, cx, cy + s * 0.3f, cx, cy + s, st, color);
        Shapes.line(ctx, cx - s, cy, cx - s * 0.3f, cy, st, color);
        Shapes.line(ctx, cx + s * 0.3f, cy, cx + s, cy, st, color);
    }

    public static void heart(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        Shapes.circle(ctx, cx - s * 0.4f, cy - s * 0.25f, s * 0.42f, color);
        Shapes.circle(ctx, cx + s * 0.4f, cy - s * 0.25f, s * 0.42f, color);
        Shapes.line(ctx, cx - s * 0.72f, cy, cx, cy + s * 0.75f, s * 0.42f, color);
        Shapes.line(ctx, cx + s * 0.72f, cy, cx, cy + s * 0.75f, s * 0.42f, color);
    }

    public static void wave(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        Shapes.ring(ctx, cx, cy, s * 0.35f, stroke(size), color);
        Shapes.ring(ctx, cx, cy, s * 0.85f, stroke(size), ColorUtil.fade(color, 0.6f));
    }

    public static void flame(DrawContext ctx, float cx, float cy, float size, int color) {
        float s = size * 0.5f;
        Shapes.circle(ctx, cx, cy + s * 0.3f, s * 0.55f, color);
        Shapes.line(ctx, cx - s * 0.4f, cy + s * 0.05f, cx + s * 0.05f, cy - s * 0.95f, s * 0.35f, color);
        Shapes.line(ctx, cx + s * 0.45f, cy + s * 0.1f, cx + s * 0.25f, cy - s * 0.45f, s * 0.3f, color);
    }

    public static void close(DrawContext ctx, float cx, float cy, float size, float stroke, int color) {
        float s = size * 0.5f;
        Shapes.line(ctx, cx - s, cy - s, cx + s, cy + s, stroke, color);
        Shapes.line(ctx, cx - s, cy + s, cx + s, cy - s, stroke, color);
    }

    /** Picks a fitting icon for a module from its name. */
    public static Painter forModule(dev.voidvisuals.module.Module module) {
        String n = module.name().toLowerCase(java.util.Locale.ROOT);
        if (n.contains("sky") || n.contains("time")) return Icons::sun;
        if (n.contains("atmos") || n.contains("weather") || n.contains("fog")) return Icons::cloud;
        if (n.contains("particle") || n.contains("cube") || n.contains("totem")) return Icons::sparkle;
        if (n.contains("vibrant") || n.contains("pale") || n.contains("tint") || n.contains("color") || n.contains("clear")) return Icons::drop;
        if (n.contains("shock") || n.contains("wave")) return Icons::wave;
        if (n.contains("crosshair")) return Icons::crosshair;
        if (n.contains("fire")) return Icons::flame;
        if (n.contains("cosmetic")) return Icons::shirt;
        if (n.contains("pack")) return Icons::layers;
        if (n.contains("cart") || n.contains("crystal")) return Icons::cube;
        if (n.contains("cham") || n.contains("glass") || n.contains("hand") || n.contains("item")) return Icons::eye;
        if (n.contains("shield") || n.contains("hit") || n.contains("damage")) return Icons::sword;
        return module.category() == dev.voidvisuals.module.Category.PVP ? Icons::sword : Icons::sparkle;
    }
}
