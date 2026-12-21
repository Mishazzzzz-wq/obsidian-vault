package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Paint;
import dev.voidvisuals.util.ColorUtil;

/**
 * A flat voxel model built once from a shape function, like a high-resolution item sprite that is
 * extruded per pixel. Cells either take their color from the cosmetic's style (a gradient
 * coordinate {@code u}, so the wardrobe can recolor them) or have a fixed color. Each cell has its
 * own thickness, so guards, gems and handles stand out from a thin blade.
 *
 * <p>Model space: one voxel is {@link #size} blocks, the grip is at the origin, +Y runs along the
 * handle toward the blade, +X across, Z is the thickness.
 */
final class VoxelArt {
    /** Fills a cell; x and y are the cell's center in voxels. */
    @FunctionalInterface
    interface Shape {
        void cell(float x, float y, Cell out);
    }

    /** What a shape function writes for one cell. Defaults to empty. */
    static final class Cell {
        boolean filled;
        boolean styled;
        boolean emissive;
        float u;
        float mix;
        int color;
        int depth;

        /** A cell colored by the style's gradient at u, lightened (mix > 0) or darkened (mix < 0). */
        void style(float u, float mix, int depth) {
            filled = true;
            styled = true;
            this.u = u;
            this.mix = mix;
            this.depth = depth;
        }

        /** A cell with a fixed color. */
        void fixed(int color, int depth) {
            filled = true;
            styled = false;
            this.color = color;
            this.depth = depth;
        }

        void glowing() {
            emissive = true;
        }

        boolean empty() {
            return !filled;
        }
    }

    /** Half-thickness per depth step, in voxels (depth 1 is 1.5 voxels thick). */
    private static final float DEPTH = 0.75f;

    final float size;
    private final int x0;
    private final int y0;
    private final int w;
    private final int h;
    private final boolean[] styled;
    private final boolean[] emissive;
    private final float[] u;
    private final float[] mix;
    private final int[] color;
    private final int[] depth;
    /** Per-frame scratch: the final front color of each cell. */
    private final int[] shaded;
    /** Gradient sway for flame-like blades: how far u moves, 0 for none. */
    float flow;

    VoxelArt(float size, int minX, int minY, int maxX, int maxY, Shape shape) {
        this.size = size;
        this.x0 = minX;
        this.y0 = minY;
        this.w = maxX - minX;
        this.h = maxY - minY;
        int n = w * h;
        styled = new boolean[n];
        emissive = new boolean[n];
        u = new float[n];
        mix = new float[n];
        color = new int[n];
        depth = new int[n];
        shaded = new int[n];
        Cell c = new Cell();
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                c.filled = false;
                c.styled = false;
                c.emissive = false;
                c.mix = 0f;
                c.u = 0f;
                shape.cell(x0 + i + 0.5f, y0 + j + 0.5f, c);
                int k = j * w + i;
                if (!c.filled) {
                    continue;
                }
                styled[k] = c.styled;
                emissive[k] = c.emissive;
                u[k] = c.u;
                mix[k] = c.mix;
                color[k] = c.color;
                depth[k] = Math.max(1, c.depth);
            }
        }
    }

    int width() {
        return w;
    }

    int height() {
        return h;
    }

    int minX() {
        return x0;
    }

    int minY() {
        return y0;
    }

    int depthAt(int i, int j) {
        return i < 0 || j < 0 || i >= w || j >= h ? 0 : depth[j * w + i];
    }

    /** Front color of a cell for the given paint and light (0..1); 0 when empty. */
    int colorAt(int i, int j, Paint paint, float light, float time) {
        int k = j * w + i;
        if (depth[k] == 0) {
            return 0;
        }
        int c;
        if (styled[k]) {
            float uu = u[k];
            if (flow > 0f) {
                uu += flow * (float) Math.sin(time * 3.2f + (y0 + j) * 0.55f + (x0 + i) * 0.2f);
            }
            c = paint.base(Math.max(0f, Math.min(1f, uu)));
            float m = mix[k];
            if (m > 0f) {
                c = ColorUtil.lerp(c, 0xFFFFFFFF, m);
            } else if (m < 0f) {
                c = ColorUtil.lerp(c, 0xFF000000, -m);
            }
        } else {
            c = color[k];
        }
        return emissive[k] ? c : scale(c, light);
    }

    /** Draws the model at the brush's current transform. */
    void draw(Brush b, float light, float opacity) {
        Paint paint = b.paint();
        float time = b.time();
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                shaded[j * w + i] = colorAt(i, j, paint, light, time);
            }
        }
        int alpha = Math.round(255f * Math.max(0f, Math.min(1f, opacity)));
        float s = size;
        // Front and back faces, merged along rows of equal color and thickness.
        for (int j = 0; j < h; j++) {
            float y1 = (y0 + j) * s;
            float y2 = y1 + s;
            int i = 0;
            while (i < w) {
                int k = j * w + i;
                int d = depth[k];
                if (d == 0) {
                    i++;
                    continue;
                }
                int c = shaded[k];
                int e = i + 1;
                while (e < w && depth[j * w + e] == d && shaded[j * w + e] == c) {
                    e++;
                }
                float xa = (x0 + i) * s;
                float xb = (x0 + e) * s;
                float z = d * s * DEPTH;
                int front = ColorUtil.withAlpha(c, alpha);
                int back = ColorUtil.withAlpha(scale(c, emissive[k] ? 0.9f : 0.72f), alpha);
                b.rawQuad(xa, y1, z, xb, y1, z, xb, y2, z, xa, y2, z, front, front, front, front, false);
                b.rawQuad(xa, y1, -z, xa, y2, -z, xb, y2, -z, xb, y1, -z, back, back, back, back, false);
                i = e;
            }
        }
        // Side walls wherever a neighbour is thinner (or missing).
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int k = j * w + i;
                int d = depth[k];
                if (d == 0) {
                    continue;
                }
                int c = shaded[k];
                boolean glow = emissive[k];
                float xa = (x0 + i) * s;
                float xb = xa + s;
                float ya = (y0 + j) * s;
                float yb = ya + s;
                float z = d * s * DEPTH;
                side(b, xa, yb, xb, yb, z, depthAt(i, j + 1) * s * DEPTH, shadeSide(c, glow, 0.95f), alpha);
                side(b, xb, ya, xa, ya, z, depthAt(i, j - 1) * s * DEPTH, shadeSide(c, glow, 0.6f), alpha);
                side(b, xb, yb, xb, ya, z, depthAt(i + 1, j) * s * DEPTH, shadeSide(c, glow, 0.8f), alpha);
                side(b, xa, ya, xa, yb, z, depthAt(i - 1, j) * s * DEPTH, shadeSide(c, glow, 0.74f), alpha);
            }
        }
    }

    /** A wall along the edge (ax, ay)-(bx, by) from the neighbour's thickness out to this cell's. */
    private static void side(Brush b, float ax, float ay, float bx, float by, float z, float nz, int c, int alpha) {
        if (nz >= z) {
            return;
        }
        int col = ColorUtil.withAlpha(c, alpha);
        if (nz <= 0f) {
            b.rawQuad(ax, ay, -z, bx, by, -z, bx, by, z, ax, ay, z, col, col, col, col, false);
            return;
        }
        b.rawQuad(ax, ay, nz, bx, by, nz, bx, by, z, ax, ay, z, col, col, col, col, false);
        b.rawQuad(ax, ay, -z, bx, by, -z, bx, by, -nz, ax, ay, -nz, col, col, col, col, false);
    }

    private static int shadeSide(int c, boolean glow, float f) {
        return scale(c, glow ? 0.85f + 0.15f * f : f);
    }

    static int scale(int c, float f) {
        return ColorUtil.argb(ColorUtil.alpha(c), Math.min(255, Math.round(ColorUtil.red(c) * f)),
                Math.min(255, Math.round(ColorUtil.green(c) * f)), Math.min(255, Math.round(ColorUtil.blue(c) * f)));
    }

    // ------------------------------------------------------------ shape helpers

    /** Distance from (px, py) to the segment (ax, ay)-(bx, by), and where along it (0..1). */
    static float segDist(float px, float py, float ax, float ay, float bx, float by, float[] t) {
        float dx = bx - ax;
        float dy = by - ay;
        float len2 = dx * dx + dy * dy;
        float k = len2 < 1e-6f ? 0f : ((px - ax) * dx + (py - ay) * dy) / len2;
        k = Math.max(0f, Math.min(1f, k));
        if (t != null) {
            t[0] = k;
        }
        float qx = ax + dx * k - px;
        float qy = ay + dy * k - py;
        return (float) Math.sqrt(qx * qx + qy * qy);
    }

    /**
     * True when (px, py) lies on a tapered stroke through the points {x0, y0, x1, y1, ...}: its
     * half-width runs from w0 at the first point to w1 at the last. t[0] gets the position along
     * the whole stroke (0..1).
     */
    static boolean stroke(float px, float py, float[] pts, float w0, float w1, float[] t) {
        int segs = pts.length / 2 - 1;
        float best = Float.MAX_VALUE;
        float bestT = 0f;
        float[] tmp = new float[1];
        for (int s = 0; s < segs; s++) {
            float d = segDist(px, py, pts[s * 2], pts[s * 2 + 1], pts[s * 2 + 2], pts[s * 2 + 3], tmp);
            float along = (s + tmp[0]) / segs;
            float width = w0 + (w1 - w0) * along;
            if (d - width < best) {
                best = d - width;
                bestT = along;
            }
        }
        if (t != null) {
            t[0] = bestT;
        }
        return best <= 0f;
    }

    /**
     * Like {@link #stroke}, for curved blades: out[0] gets the position along the stroke (0..1) and
     * out[1] the side, -1..1 across the width (negative on the right of the direction of travel).
     */
    static boolean blade(float px, float py, float[] pts, float w0, float w1, float[] out) {
        int segs = pts.length / 2 - 1;
        float best = Float.MAX_VALUE;
        float[] tmp = new float[1];
        for (int s = 0; s < segs; s++) {
            float ax = pts[s * 2];
            float ay = pts[s * 2 + 1];
            float bx = pts[s * 2 + 2];
            float by = pts[s * 2 + 3];
            float d = segDist(px, py, ax, ay, bx, by, tmp);
            float along = (s + tmp[0]) / segs;
            float width = w0 + (w1 - w0) * along;
            if (d - width < best) {
                best = d - width;
                float dx = bx - ax;
                float dy = by - ay;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                float cross = len < 1e-6f ? 0f : (dx * (py - ay) - dy * (px - ax)) / len;
                out[0] = along;
                out[1] = Math.max(-1f, Math.min(1f, cross / Math.max(0.01f, width)));
            }
        }
        return best <= 0f;
    }

    static int hash(int x, int y) {
        int k = x * 73856093 ^ y * 19349663;
        k ^= k >>> 13;
        k *= 0x5bd1e995;
        k ^= k >>> 15;
        return k & 0x7fffffff;
    }
}
