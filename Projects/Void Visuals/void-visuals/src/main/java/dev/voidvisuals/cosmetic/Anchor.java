package dev.voidvisuals.cosmetic;

/**
 * Where a cosmetic's model space is attached. Model space: +Y up, +Z forward (the way the player
 * faces), +X to the player's left, units in blocks.
 */
public enum Anchor {
    /** Origin at the neck pivot, turned with the head (yaw and pitch). The head spans y 0..0.5. */
    HEAD,
    /** Origin at the neck pivot, turned with the body. The torso spans y -0.75..0, its back is at z -0.13. */
    BODY,
    /** Origin at the feet, turned with the body. */
    FEET,
    /** Origin at the feet, not rotated. */
    WORLD
}
