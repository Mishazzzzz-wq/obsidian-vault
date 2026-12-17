package dev.voidvisuals.cosmetic;

/**
 * Per-frame animation inputs for a cosmetic. Where it sits comes from its {@link Anchor} on the posed
 * player model; this only carries what makes it move. Angles are in degrees (MC convention).
 */
public final class Pose {
    public float bodyYaw;
    /** True while crouching (the anchors already follow the crouch; this is for extra motion). */
    public boolean sneaking;
    /** Horizontal speed in blocks per tick. */
    public float speed;
    /** Vertical speed in blocks per tick (positive up). */
    public float lift;
    /** Cape swing away from the back, degrees. */
    public float capeSwing = 6f;
    /** Walk animation phase (limb swing). */
    public float walk;
    /** Seconds, monotonic. */
    public float time;
    /** Pet position relative to the feet (pose space), and the way it faces (degrees). */
    public float petX;
    public float petY;
    public float petZ;
    public float petYaw;
    /** True when drawn in the menu preview rather than the world. */
    public boolean preview;
    /** Brightness for held weapons, 0..1 (1 elsewhere). */
    public float light = 1f;
    /** Another player's look (from the cosmetics server): your own local files must not be used. */
    public boolean remote;
}
