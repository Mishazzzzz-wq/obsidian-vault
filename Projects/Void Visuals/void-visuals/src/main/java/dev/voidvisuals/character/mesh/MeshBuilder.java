package dev.voidvisuals.character.mesh;

import java.util.Arrays;

/**
 * Sculpts a {@link Mesh} out of patches: lofts (stacked cross-sections), tubes along a path,
 * ellipsoids and free-form grids. Normals are smooth inside a patch and split between patches, so
 * separate plates keep crisp edges. Patches turn themselves the right way out.
 */
public final class MeshBuilder {
    /** A point of a grid: u and v run 0..1; write x, y, z and shade into {@code out}. */
    @FunctionalInterface
    public interface Point {
        void at(float u, float v, float[] out);
    }

    /** Pushes a loft's skin in or out: angle around it, height, returns blocks (positive = out). */
    @FunctionalInterface
    public interface Relief {
        float at(float angle, float y);
    }

    private float[] pos = new float[3 * 1024];
    private float[] nrm = new float[3 * 1024];
    private float[] shade = new float[1024];
    private byte[] surface = new byte[1024];
    private int[] tris = new int[3 * 2048];
    private int verts;
    private int indices;
    private Surface current = Surface.STEEL;
    private boolean mirror;

    public MeshBuilder surface(Surface s) {
        current = s;
        return this;
    }

    /** Builds the following patches mirrored left to right. */
    public MeshBuilder mirror(boolean on) {
        mirror = on;
        return this;
    }

    private int vertex(float x, float y, float z, float sh, Surface s) {
        if (verts == shade.length) {
            int n = verts * 2;
            pos = Arrays.copyOf(pos, n * 3);
            nrm = Arrays.copyOf(nrm, n * 3);
            shade = Arrays.copyOf(shade, n);
            surface = Arrays.copyOf(surface, n);
        }
        pos[verts * 3] = mirror ? -x : x;
        pos[verts * 3 + 1] = y;
        pos[verts * 3 + 2] = z;
        shade[verts] = sh;
        surface[verts] = (byte) s.ordinal();
        return verts++;
    }

    private void triangle(int a, int b, int c) {
        if (indices + 3 > tris.length) {
            tris = Arrays.copyOf(tris, tris.length * 2);
        }
        tris[indices++] = a;
        tris[indices++] = b;
        tris[indices++] = c;
    }

    // ------------------------------------------------------------ patches

    /** A closed-looking patch that faces away from its own middle. */
    public void grid(int nu, int nv, boolean wrapU, Point f) {
        patch(nu, nv, wrapU, f, null, false);
    }

    /** An open sheet that faces away from the point (fx, fy, fz). */
    public void sheet(int nu, int nv, Point f, float fx, float fy, float fz) {
        patch(nu, nv, false, f, new float[]{mirror ? -fx : fx, fy, fz}, false);
    }

    /** A patch that faces its own middle: the inside of a hood or skirt. */
    public void inside(int nu, int nv, boolean wrapU, Point f) {
        patch(nu, nv, wrapU, f, null, true);
    }

    /** Set by a {@link Point} to give single vertices another surface; reset for every vertex. */
    public Surface paint;

    private void patch(int nu, int nv, boolean wrapU, Point f, float[] away, boolean inward) {
        int first = verts;
        int start = indices;
        int cols = wrapU ? nu : nu + 1;
        float[] p = new float[4];
        for (int j = 0; j <= nv; j++) {
            for (int i = 0; i < cols; i++) {
                p[3] = 1f;
                paint = current;
                f.at(i / (float) nu, j / (float) nv, p);
                vertex(p[0], p[1], p[2], p[3], paint);
            }
        }
        for (int j = 0; j < nv; j++) {
            for (int i = 0; i < nu; i++) {
                int i1 = (i + 1) % cols;
                int a = first + j * cols + i;
                int b = first + j * cols + i1;
                int c = first + (j + 1) * cols + i1;
                int d = first + (j + 1) * cols + i;
                // Split along the shorter diagonal: smoother on curved plates. Both triangles start at the
                // same corner, so they can be drawn as one quad.
                if (dist(a, c) <= dist(b, d)) {
                    solid(a, b, c);
                    solid(a, c, d);
                } else {
                    solid(b, c, d);
                    solid(b, d, a);
                }
            }
        }
        turnOut(first, start, away, inward);
        smooth(first, start);
    }

    private void solid(int a, int b, int c) {
        if (dist(a, b) > 1e-12f && dist(b, c) > 1e-12f && dist(c, a) > 1e-12f) {
            triangle(a, b, c);
        }
    }

    private float dist(int a, int b) {
        float x = pos[a * 3] - pos[b * 3];
        float y = pos[a * 3 + 1] - pos[b * 3 + 1];
        float z = pos[a * 3 + 2] - pos[b * 3 + 2];
        return x * x + y * y + z * z;
    }

    /** Flips the patch's triangles when most of its area faces the wrong way. */
    private void turnOut(int first, int start, float[] away, boolean inward) {
        float cx = 0f;
        float cy = 0f;
        float cz = 0f;
        if (away != null) {
            cx = away[0];
            cy = away[1];
            cz = away[2];
        } else {
            int n = verts - first;
            for (int v = first; v < verts; v++) {
                cx += pos[v * 3] / n;
                cy += pos[v * 3 + 1] / n;
                cz += pos[v * 3 + 2] / n;
            }
        }
        float[] n = new float[3];
        double facing = 0;
        for (int t = start; t < indices; t += 3) {
            normal(tris[t], tris[t + 1], tris[t + 2], n);
            int a = tris[t] * 3;
            facing += n[0] * (pos[a] - cx) + n[1] * (pos[a + 1] - cy) + n[2] * (pos[a + 2] - cz);
        }
        if (facing < 0 != inward) {
            for (int t = start; t < indices; t += 3) {
                int b = tris[t + 1];
                tris[t + 1] = tris[t + 2];
                tris[t + 2] = b;
            }
        }
    }

    private void normal(int a, int b, int c, float[] n) {
        a *= 3;
        b *= 3;
        c *= 3;
        float ux = pos[b] - pos[a], uy = pos[b + 1] - pos[a + 1], uz = pos[b + 2] - pos[a + 2];
        float vx = pos[c] - pos[a], vy = pos[c + 1] - pos[a + 1], vz = pos[c + 2] - pos[a + 2];
        n[0] = uy * vz - uz * vy;
        n[1] = uz * vx - ux * vz;
        n[2] = ux * vy - uy * vx;
    }

    private void smooth(int first, int start) {
        float[] n = new float[3];
        for (int t = start; t < indices; t += 3) {
            normal(tris[t], tris[t + 1], tris[t + 2], n);
            for (int k = 0; k < 3; k++) {
                int o = tris[t + k] * 3;
                nrm[o] += n[0];
                nrm[o + 1] += n[1];
                nrm[o + 2] += n[2];
            }
        }
        for (int v = first; v < verts; v++) {
            int o = v * 3;
            float len = (float) Math.sqrt(nrm[o] * nrm[o] + nrm[o + 1] * nrm[o + 1] + nrm[o + 2] * nrm[o + 2]);
            if (len > 1e-12f) {
                nrm[o] /= len;
                nrm[o + 1] /= len;
                nrm[o + 2] /= len;
            } else {
                nrm[o + 1] = 1f;
            }
        }
    }

    // ------------------------------------------------------------ shapes

    /**
     * Stacked cross-sections. Each ring is {y, rx, rz, cx, cz, shade}; trailing values may be left
     * out (centered, shade 1). {@code power} 2 is an ellipse, higher is boxier. {@code sub} rows per
     * step: 1 keeps the rings as hard steps (plates), more curves smoothly through them.
     */
    public void loft(int sides, int sub, float power, Relief relief, float[]... rings) {
        int rows = (rings.length - 1) * sub;
        float[] r = new float[6];
        grid(sides, rows, true, (u, v, out) -> {
            ring(rings, v * (rings.length - 1), sub > 1, r);
            around(u, power, r, relief, out);
        });
    }

    /** The inside of a loft, for cloth you can look into. */
    public void lining(int sides, int sub, float power, Relief relief, float[]... rings) {
        float[] r = new float[6];
        inside(sides, (rings.length - 1) * sub, true, (u, v, out) -> {
            ring(rings, v * (rings.length - 1), sub > 1, r);
            around(u, power, r, relief, out);
        });
    }

    private static void around(float u, float power, float[] r, Relief relief, float[] out) {
        float a = u * (float) Math.PI * 2f;
        float c = (float) Math.cos(a);
        float s = (float) Math.sin(a);
        float ex = 2f / power;
        float px = Math.signum(c) * (float) Math.pow(Math.abs(c), ex);
        float pz = Math.signum(s) * (float) Math.pow(Math.abs(s), ex);
        float d = relief == null ? 0f : relief.at(a, r[0]);
        out[0] = r[3] + px * (r[1] + d);
        out[1] = r[0];
        out[2] = r[4] + pz * (r[2] + d);
        out[3] = r[5];
    }

    private static void ring(float[][] rings, float t, boolean curved, float[] out) {
        int i = Math.min(rings.length - 2, Math.max(0, (int) Math.floor(t + 1e-4f)));
        float f = Math.max(0f, Math.min(1f, t - i));
        for (int k = 0; k < 6; k++) {
            float b = value(rings[i], k);
            float c = value(rings[i + 1], k);
            if (curved && k < 5) {
                float a = value(rings[Math.max(0, i - 1)], k);
                float d = value(rings[Math.min(rings.length - 1, i + 2)], k);
                out[k] = spline(a, b, c, d, f);
            } else {
                out[k] = b + (c - b) * f;
            }
        }
    }

    private static float value(float[] ring, int k) {
        return k < ring.length ? ring[k] : k == 5 ? 1f : 0f;
    }

    public static float spline(float a, float b, float c, float d, float t) {
        return b + 0.5f * t * (c - a + t * (2f * a - 5f * b + 4f * c - d + t * (3f * (b - c) + d - a)));
    }

    /** An ellipsoid; {@code power} above 2 makes it boxier. */
    public void ball(float cx, float cy, float cz, float rx, float ry, float rz, int sides, int rows, float power) {
        float e = 2f / power;
        grid(sides, rows, true, (u, v, out) -> {
            double a = u * Math.PI * 2;
            double b = (v - 0.5) * Math.PI;
            double ring = Math.pow(Math.max(0, Math.cos(b)), e);
            out[0] = cx + rx * (float) (ring * Math.signum(Math.cos(a)) * Math.pow(Math.abs(Math.cos(a)), e));
            out[1] = cy + ry * (float) (Math.signum(Math.sin(b)) * Math.pow(Math.abs(Math.sin(b)), e));
            out[2] = cz + rz * (float) (ring * Math.signum(Math.sin(a)) * Math.pow(Math.abs(Math.sin(a)), e));
        });
    }

    /**
     * A round tube along points {x, y, z, radius, shade}. {@code loop} joins the end to the start.
     * {@code strands} above 0 twists it into a rope that makes {@code turns} turns.
     */
    public void tube(int sides, boolean loop, int strands, float turns, float[]... path) {
        int n = path.length;
        int rows = loop ? n : n - 1;
        // One frame per point, carried along the path so the tube doesn't twist by itself.
        float[][] side = new float[n][];
        float[][] up = new float[n][];
        float[] ref = null;
        for (int i = 0; i < n; i++) {
            float[] a = path[loop ? (i + n - 1) % n : Math.max(0, i - 1)];
            float[] b = path[loop ? (i + 1) % n : Math.min(n - 1, i + 1)];
            float[] d = unit(b[0] - a[0], b[1] - a[1], b[2] - a[2]);
            if (ref == null) {
                ref = Math.abs(d[2]) < 0.8f ? new float[]{0f, 0f, 1f} : new float[]{0f, 1f, 0f};
            }
            float dot = ref[0] * d[0] + ref[1] * d[1] + ref[2] * d[2];
            up[i] = unit(ref[0] - d[0] * dot, ref[1] - d[1] * dot, ref[2] - d[2] * dot);
            side[i] = new float[]{d[1] * up[i][2] - d[2] * up[i][1], d[2] * up[i][0] - d[0] * up[i][2],
                    d[0] * up[i][1] - d[1] * up[i][0]};
            ref = up[i];
        }
        int first = verts;
        int start = indices;
        for (int i = 0; i < n; i++) {
            float[] p = path[i];
            for (int k = 0; k < sides; k++) {
                double a = k * Math.PI * 2 / sides;
                float r = p[3];
                float sh = p.length > 4 ? p[4] : 1f;
                if (strands > 0) {
                    float w = (float) Math.abs(Math.cos(0.5 * strands * (a + turns * Math.PI * 2 * i / (n - 1))));
                    r *= 0.62f + 0.38f * w;
                    sh *= 0.35f + 0.65f * w;
                }
                float c = (float) Math.cos(a) * r;
                float s = (float) Math.sin(a) * r;
                vertex(p[0] + side[i][0] * c + up[i][0] * s, p[1] + side[i][1] * c + up[i][1] * s,
                        p[2] + side[i][2] * c + up[i][2] * s, sh, current);
            }
        }
        for (int i = 0; i < rows; i++) {
            int i1 = (i + 1) % n;
            for (int k = 0; k < sides; k++) {
                int k1 = (k + 1) % sides;
                int a = first + i * sides + k;
                int b = first + i * sides + k1;
                int c = first + i1 * sides + k1;
                int d = first + i1 * sides + k;
                // Mirroring turns the winding around.
                int x = mirror ? b : d;
                int y = mirror ? d : b;
                solid(a, x, c);
                solid(a, c, y);
            }
        }
        smooth(first, start);
    }

    private static float[] unit(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1e-9f ? new float[]{0f, 1f, 0f} : new float[]{x / l, y / l, z / l};
    }

    public Mesh build() {
        return new Mesh(Arrays.copyOf(pos, verts * 3), Arrays.copyOf(nrm, verts * 3), Arrays.copyOf(shade, verts),
                Arrays.copyOf(surface, verts), Arrays.copyOf(tris, indices));
    }
}
