package dev.voidvisuals.cosmetic;

/** Per-frame snapshot of the wearer that cosmetics animate from. Angles are in degrees (MC convention). */
public final class Pose {
    public float bodyYaw;
    public float headYaw;
    public float pitch;
    public boolean sneaking;
    /** Height of the neck pivot above the feet. */
    public float neckY = 1.5f;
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
}
