package dev.voidvisuals.character.mesh;

/**
 * An indexed triangle mesh with smooth normals, built once by {@link MeshBuilder}. Each vertex also
 * has a {@link Surface} and a shade (1 = open, lower = creases and gaps). Triangles are wound
 * counter-clockwise seen from outside.
 */
public final class Mesh {
    /** x y z per vertex. */
    public final float[] pos;
    public final float[] nrm;
    public final float[] shade;
    public final byte[] surface;
    public final int[] tris;

    Mesh(float[] pos, float[] nrm, float[] shade, byte[] surface, int[] tris) {
        this.pos = pos;
        this.nrm = nrm;
        this.shade = shade;
        this.surface = surface;
        this.tris = tris;
    }

    public int vertices() {
        return shade.length;
    }

    public int triangles() {
        return tris.length / 3;
    }

    /** Bends a mesh while it is drawn (cloth). {@code p} is x y z nx ny nz, changed in place. */
    @FunctionalInterface
    public interface Warp {
        void apply(float[] p);
    }
}
