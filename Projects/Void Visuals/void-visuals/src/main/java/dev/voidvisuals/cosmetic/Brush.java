package dev.voidvisuals.cosmetic;

import dev.voidvisuals.character.mesh.Mesh;
import dev.voidvisuals.character.mesh.Surface;

/**
 * Immediate-mode 3D drawing for cosmetics: a small affine transform stack plus primitives
 * (triangles, quads, boxes, cones, cylinders, rings, spheres, glow sprites). Shapes are built in
 * model space, transformed to pose space, colored by {@link Paint} and handed to a {@link Sink}.
 * Nothing here allocates per call, so it is safe in the render loop.
 */
public final class Brush {
    private static final int DEPTH = 12;
    private static final float EDGE = 0.018f;

    /** Row-major 3x4 affine matrices: [m00 m01 m02 tx, m10 m11 m12 ty, m20 m21 m22 tz]. */
    private final float[] stack = new float[DEPTH * 12];
    private int top;
    private final Paint paint = new Paint();
    private Sink sink;
    private int face;
    private boolean closed;

    // Scratch outputs of transform().
    private float ox;
    private float oy;
    private float oz;

    public Brush begin(Sink sink, Style style, float time) {
        this.sink = sink;
        this.paint.begin(style, time);
        this.top = 0;
        this.face = 0;
        this.closed = false;
        sink.cull(false);
        identity(0);
        return this;
    }

    public Paint paint() {
        return paint;
    }

    public Style style() {
        return paint.style();
    }

    public float time() {
        return paint.time();
    }

    // ------------------------------------------------------------ transform stack

    private void identity(int at) {
        int o = at * 12;
        for (int i = 0; i < 12; i++) {
            stack[o + i] = 0f;
        }
        stack[o] = 1f;
        stack[o + 5] = 1f;
        stack[o + 10] = 1f;
    }

    public Brush push() {
        if (top + 1 < DEPTH) {
            System.arraycopy(stack, top * 12, stack, (top + 1) * 12, 12);
            top++;
        }
        return this;
    }

    public Brush pop() {
        if (top > 0) {
            top--;
        }
        return this;
    }

    public Brush translate(float x, float y, float z) {
        int o = top * 12;
        stack[o + 3] += stack[o] * x + stack[o + 1] * y + stack[o + 2] * z;
        stack[o + 7] += stack[o + 4] * x + stack[o + 5] * y + stack[o + 6] * z;
        stack[o + 11] += stack[o + 8] * x + stack[o + 9] * y + stack[o + 10] * z;
        return this;
    }

    public Brush scale(float s) {
        return scale(s, s, s);
    }

    public Brush scale(float sx, float sy, float sz) {
        int o = top * 12;
        for (int r = 0; r < 3; r++) {
            stack[o + r * 4] *= sx;
            stack[o + r * 4 + 1] *= sy;
            stack[o + r * 4 + 2] *= sz;
        }
        return this;
    }

    /** Post-multiplies a rotation of {@code angle} radians about the X axis. */
    public Brush rotX(float angle) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        int o = top * 12;
        for (int r = 0; r < 3; r++) {
            float a = stack[o + r * 4 + 1];
            float b = stack[o + r * 4 + 2];
            stack[o + r * 4 + 1] = a * c + b * s;
            stack[o + r * 4 + 2] = -a * s + b * c;
        }
        return this;
    }

    public Brush rotY(float angle) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        int o = top * 12;
        for (int r = 0; r < 3; r++) {
            float a = stack[o + r * 4];
            float b = stack[o + r * 4 + 2];
            stack[o + r * 4] = a * c - b * s;
            stack[o + r * 4 + 2] = a * s + b * c;
        }
        return this;
    }

    public Brush rotZ(float angle) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        int o = top * 12;
        for (int r = 0; r < 3; r++) {
            float a = stack[o + r * 4];
            float b = stack[o + r * 4 + 1];
            stack[o + r * 4] = a * c + b * s;
            stack[o + r * 4 + 1] = -a * s + b * c;
        }
        return this;
    }

    private void transform(float x, float y, float z) {
        int o = top * 12;
        ox = stack[o] * x + stack[o + 1] * y + stack[o + 2] * z + stack[o + 3];
        oy = stack[o + 4] * x + stack[o + 5] * y + stack[o + 6] * z + stack[o + 7];
        oz = stack[o + 8] * x + stack[o + 9] * y + stack[o + 10] * z + stack[o + 11];
    }

    /**
     * Declares that the next primitives are faces of closed shapes wound outward, so a sink
     * without depth testing may skip faces turned away. Returns the previous value.
     */
    public boolean closed(boolean on) {
        boolean was = closed;
        if (was != on) {
            closed = on;
            sink.cull(on);
        }
        return was;
    }

    /** True when the current matrix mirrors (negative determinant), which flips winding. */
    private boolean mirrored() {
        int o = top * 12;
        float a = stack[o], b = stack[o + 1], c = stack[o + 2];
        float d = stack[o + 4], e = stack[o + 5], f = stack[o + 6];
        float g = stack[o + 8], h = stack[o + 9], i = stack[o + 10];
        return a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g) < 0f;
    }

    /** Approximate uniform scale of the current matrix (for sprite sizes). */
    private float currentScale() {
        int o = top * 12;
        return (float) Math.sqrt(stack[o] * stack[o] + stack[o + 4] * stack[o + 4] + stack[o + 8] * stack[o + 8]);
    }

    // ------------------------------------------------------------ primitives

    /** A triangle in model space; u values feed gradients. */
    public void tri(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                    float u1, float u2, float u3) {
        transform(x1, y1, z1);
        float ax = ox, ay = oy, az = oz;
        transform(x2, y2, z2);
        float bx = ox, by = oy, bz = oz;
        transform(x3, y3, z3);
        emitTri(ax, ay, az, bx, by, bz, ox, oy, oz, u1, u2, u3, true, true, true);
    }

    /** A quad (corners in order) in model space. */
    public void quad(float x1, float y1, float z1, float x2, float y2, float z2,
                     float x3, float y3, float z3, float x4, float y4, float z4,
                     float u1, float u2, float u3, float u4) {
        transform(x1, y1, z1);
        float ax = ox, ay = oy, az = oz;
        transform(x2, y2, z2);
        float bx = ox, by = oy, bz = oz;
        transform(x3, y3, z3);
        float cx = ox, cy = oy, cz = oz;
        transform(x4, y4, z4);
        float dx = ox, dy = oy, dz = oz;
        // Edge flags skip the shared diagonal so outlines show the quad, not two triangles.
        emitTri(ax, ay, az, bx, by, bz, cx, cy, cz, u1, u2, u3, true, true, false);
        face--;
        emitTri(ax, ay, az, cx, cy, cz, dx, dy, dz, u1, u3, u4, false, true, true);
    }

    private void emitTri(float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                         float u1, float u2, float u3, boolean e1, boolean e2, boolean e3) {
        float ux = bx - ax, uy = by - ay, uz = bz - az;
        float vx = cx - ax, vy = cy - ay, vz = cz - az;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-9f) {
            return;
        }
        nx /= len;
        ny /= len;
        nz /= len;
        int f = face++;
        boolean add = paint.additive();
        if (paint.style().material == Material.OUTLINE) {
            int c = paint.color(u1, nx, ny, nz, ay, f);
            if (e1) edge(ax, ay, az, bx, by, bz, nx, ny, nz, c);
            if (e2) edge(bx, by, bz, cx, cy, cz, nx, ny, nz, c);
            if (e3) edge(cx, cy, cz, ax, ay, az, nx, ny, nz, c);
            return;
        }
        if (closed && mirrored()) {
            sink.triangle(ax, ay, az, cx, cy, cz, bx, by, bz,
                    paint.color(u1, nx, ny, nz, ay, f), paint.color(u3, nx, ny, nz, cy, f), paint.color(u2, nx, ny, nz, by, f), add);
            return;
        }
        sink.triangle(ax, ay, az, bx, by, bz, cx, cy, cz,
                paint.color(u1, nx, ny, nz, ay, f), paint.color(u2, nx, ny, nz, by, f), paint.color(u3, nx, ny, nz, cy, f), add);
    }

    private void edge(float ax, float ay, float az, float bx, float by, float bz, float nx, float ny, float nz, int c) {
        edge(ax, ay, az, bx, by, bz, nx, ny, nz, 1f, c);
    }

    private void edge(float ax, float ay, float az, float bx, float by, float bz, float nx, float ny, float nz, float thick, int c) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float px = ny * dz - nz * dy;
        float py = nz * dx - nx * dz;
        float pz = nx * dy - ny * dx;
        float len = (float) Math.sqrt(px * px + py * py + pz * pz);
        if (len < 1e-9f) {
            return;
        }
        float w = EDGE * thick * Math.max(0.5f, currentScale());
        px = px / len * w;
        py = py / len * w;
        pz = pz / len * w;
        sink.triangle(ax - px, ay - py, az - pz, bx - px, by - py, bz - pz, bx + px, by + py, bz + pz, c, c, c, true);
        sink.triangle(ax - px, ay - py, az - pz, bx + px, by + py, bz + pz, ax + px, ay + py, az + pz, c, c, c, true);
    }

    /** A quad with explicit colors (bypasses the material), for patterned surfaces like capes. */
    public void rawQuad(float x1, float y1, float z1, float x2, float y2, float z2,
                        float x3, float y3, float z3, float x4, float y4, float z4,
                        int c1, int c2, int c3, int c4, boolean additive) {
        transform(x1, y1, z1);
        float ax = ox, ay = oy, az = oz;
        transform(x2, y2, z2);
        float bx = ox, by = oy, bz = oz;
        transform(x3, y3, z3);
        float cx = ox, cy = oy, cz = oz;
        transform(x4, y4, z4);
        if (closed && mirrored()) {
            sink.triangle(ax, ay, az, cx, cy, cz, bx, by, bz, c1, c3, c2, additive);
            sink.triangle(ax, ay, az, ox, oy, oz, cx, cy, cz, c1, c4, c3, additive);
            return;
        }
        sink.triangle(ax, ay, az, bx, by, bz, cx, cy, cz, c1, c2, c3, additive);
        sink.triangle(ax, ay, az, cx, cy, cz, ox, oy, oz, c1, c3, c4, additive);
    }

    /** Axis-aligned box centered at (cx, cy, cz) with half extents. */
    public void box(float cx, float cy, float cz, float hx, float hy, float hz, float u) {
        float x0 = cx - hx, x1 = cx + hx, y0 = cy - hy, y1 = cy + hy, z0 = cz - hz, z1 = cz + hz;
        boolean was = closed(true);
        quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, u, u, u, u);
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u, u, u, u);
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u, u, u, u);
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u, u, u, u);
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u, u, u, u);
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u, u, u, u);
        closed(was);
    }

    /** Cone with its base circle at y and apex at y + h (h may be negative). */
    public void cone(float cx, float y, float cz, float radius, float h, int segments, float uBase, float uTip) {
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2 / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2 / segments);
            tri(cx + cos(a0) * radius, y, cz + sin(a0) * radius, cx, y + h, cz,
                    cx + cos(a1) * radius, y, cz + sin(a1) * radius, uBase + i / (float) segments * 0.2f, uTip, uBase);
        }
    }

    /** Open cylinder (side only) between y and y + h; optional caps. */
    public void cylinder(float cx, float y, float cz, float r0, float r1, float h, int segments, boolean caps, float u0, float u1) {
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2 / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2 / segments);
            quad(cx + cos(a0) * r0, y, cz + sin(a0) * r0, cx + cos(a1) * r0, y, cz + sin(a1) * r0,
                    cx + cos(a1) * r1, y + h, cz + sin(a1) * r1, cx + cos(a0) * r1, y + h, cz + sin(a0) * r1, u0, u0, u1, u1);
            if (caps) {
                tri(cx, y, cz, cx + cos(a1) * r0, y, cz + sin(a1) * r0, cx + cos(a0) * r0, y, cz + sin(a0) * r0, u0, u0, u0);
                tri(cx, y + h, cz, cx + cos(a0) * r1, y + h, cz + sin(a0) * r1, cx + cos(a1) * r1, y + h, cz + sin(a1) * r1, u1, u1, u1);
            }
        }
    }

    /** Flat ring (annulus) in the XZ plane at height y; u runs around the ring. */
    public void ring(float cx, float y, float cz, float radius, float width, int segments) {
        float in = Math.max(0f, radius - width * 0.5f);
        float out = radius + width * 0.5f;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (i * Math.PI * 2 / segments);
            float a1 = (float) ((i + 1) * Math.PI * 2 / segments);
            float u0 = i / (float) segments;
            float u1 = (i + 1) / (float) segments;
            quad(cx + cos(a0) * in, y, cz + sin(a0) * in, cx + cos(a0) * out, y, cz + sin(a0) * out,
                    cx + cos(a1) * out, y, cz + sin(a1) * out, cx + cos(a1) * in, y, cz + sin(a1) * in, u0, u0, u1, u1);
        }
    }

    /** A thick band: ring with height (outer wall, inner wall, top and bottom). */
    public void band(float cx, float y, float cz, float radius, float width, float height, int segments) {
        float in = Math.max(0f, radius - width * 0.5f);
        float out = radius + width * 0.5f;
        cylinder(cx, y, cz, out, out, height, segments, false, 0f, 1f);
        cylinder(cx, y, cz, in, in, height, segments, false, 0f, 1f);
        ring(cx, y, cz, radius, width, segments);
        ring(cx, y + height, cz, radius, width, segments);
    }

    /** Low-poly UV sphere. */
    public void sphere(float cx, float cy, float cz, float r, int rings, int segments, float u) {
        for (int i = 0; i < rings; i++) {
            float t0 = (float) (Math.PI * i / rings - Math.PI / 2);
            float t1 = (float) (Math.PI * (i + 1) / rings - Math.PI / 2);
            float y0 = sin(t0) * r, y1 = sin(t1) * r;
            float r0 = cos(t0) * r, r1 = cos(t1) * r;
            for (int j = 0; j < segments; j++) {
                float a0 = (float) (j * Math.PI * 2 / segments);
                float a1 = (float) ((j + 1) * Math.PI * 2 / segments);
                float uu = u + j / (float) segments * 0.15f;
                quad(cx + cos(a0) * r0, cy + y0, cz + sin(a0) * r0, cx + cos(a1) * r0, cy + y0, cz + sin(a1) * r0,
                        cx + cos(a1) * r1, cy + y1, cz + sin(a1) * r1, cx + cos(a0) * r1, cy + y1, cz + sin(a0) * r1, uu, uu, uu, uu);
            }
        }
    }

    /** A flat diamond/blade shape in the XY plane (for feathers, flames, crystals). */
    public void blade(float x0, float y0, float x1, float y1, float width, float uRoot, float uTip) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-6f) {
            return;
        }
        float px = -dy / len * width;
        float py = dx / len * width;
        float mx = x0 + dx * 0.35f;
        float my = y0 + dy * 0.35f;
        quad(x0, y0, 0f, mx + px, my + py, 0f, x1, y1, 0f, mx - px, my - py, 0f, uRoot, (uRoot + uTip) * 0.5f, uTip, (uRoot + uTip) * 0.5f);
    }

    /** A glow sprite at a model-space point, colored by the style's glow strength. */
    public void glow(float x, float y, float z, float size, float u, float strength) {
        transform(x, y, z);
        int c = paint.glowColor(u, strength);
        if ((c >>> 24) > 2) {
            sink.glow(ox, oy, oz, size * currentScale(), c);
        }
    }

    /** A glow sprite with a fixed color (not the style's), scaled by the style's glow and opacity. */
    public void glowColor(float x, float y, float z, float size, int color, float strength) {
        transform(x, y, z);
        Style s = paint.style();
        int a = Math.round(255f * Math.max(0f, Math.min(1f, strength * s.glow * s.opacity)));
        if (a > 2) {
            sink.glow(ox, oy, oz, size * currentScale(), (color & 0xFFFFFF) | a << 24);
        }
    }

    // Scratch for mesh(): transformed vertices and their colors.
    private float[] meshPos = new float[0];
    private int[] meshColor = new int[0];
    private final float[] warped = new float[6];

    /**
     * Draws a sculpted mesh with smooth shading. {@code palette} holds one color per {@link Surface};
     * {@code warp} may bend it on the way (cloth), or be null. Every vertex is moved and lit once,
     * however many triangles share it.
     */
    public void mesh(Mesh m, int[] palette, Mesh.Warp warp) {
        int n = m.vertices();
        if (meshColor.length < n) {
            meshPos = new float[n * 3];
            meshColor = new int[n];
        }
        int o = top * 12;
        float inv = 1f / Math.max(1e-6f, currentScale());
        float[] w = warped;
        for (int i = 0; i < n; i++) {
            int k = i * 3;
            for (int a = 0; a < 3; a++) {
                w[a] = m.pos[k + a];
                w[a + 3] = m.nrm[k + a];
            }
            if (warp != null) {
                warp.apply(w);
            }
            transform(w[0], w[1], w[2]);
            meshPos[k] = ox;
            meshPos[k + 1] = oy;
            meshPos[k + 2] = oz;
            float nx = (stack[o] * w[3] + stack[o + 1] * w[4] + stack[o + 2] * w[5]) * inv;
            float ny = (stack[o + 4] * w[3] + stack[o + 5] * w[4] + stack[o + 6] * w[5]) * inv;
            float nz = (stack[o + 8] * w[3] + stack[o + 9] * w[4] + stack[o + 10] * w[5]) * inv;
            int s = m.surface[i];
            meshColor[i] = paint.surface(Surface.of(s), palette[s], fract(oy * 0.5f), nx, ny, nz, oy, m.shade[i], i);
        }
        boolean add = paint.additive();
        boolean lines = paint.style().material == Material.OUTLINE;
        boolean was = closed(true);
        boolean flip = mirrored();
        int[] t = m.tris;
        for (int i = 0; i < t.length; i += 3) {
            int a = t[i], b = t[i + (flip ? 2 : 1)], c = t[i + (flip ? 1 : 2)];
            int pa = a * 3, pb = b * 3, pc = c * 3;
            if (lines) {
                edge(meshPos[pa], meshPos[pa + 1], meshPos[pa + 2], meshPos[pb], meshPos[pb + 1], meshPos[pb + 2],
                        m.nrm[pa], m.nrm[pa + 1], m.nrm[pa + 2], 0.25f, meshColor[a]);
                continue;
            }
            sink.triangle(meshPos[pa], meshPos[pa + 1], meshPos[pa + 2], meshPos[pb], meshPos[pb + 1], meshPos[pb + 2],
                    meshPos[pc], meshPos[pc + 1], meshPos[pc + 2], meshColor[a], meshColor[b], meshColor[c], add);
        }
        closed(was);
    }

    private static float fract(float v) {
        return v - (float) Math.floor(v);
    }

    static float cos(float a) {
        return (float) Math.cos(a);
    }

    static float sin(float a) {
        return (float) Math.sin(a);
    }
}
