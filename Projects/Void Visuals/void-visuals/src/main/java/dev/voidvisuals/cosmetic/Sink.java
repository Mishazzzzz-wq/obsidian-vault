package dev.voidvisuals.cosmetic;

/**
 * Where a {@link Brush} sends finished geometry. Coordinates are in "pose space": blocks, world axes,
 * origin at the player's feet. The world sink adds the player's position; the GUI sink projects
 * them into the menu's player preview.
 */
public interface Sink {
    void triangle(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                  int c1, int c2, int c3, boolean additive);

    /**
     * Marks the following triangles as faces of a closed shape, wound outward (or not). A sink
     * without a depth buffer may drop the ones facing away; others can ignore it.
     */
    default void cull(boolean closed) {
    }

    /** A soft camera-facing glow sprite. */
    void glow(float x, float y, float z, float size, int color);
}
