package dev.voidvisuals.cosmetic;

/**
 * Which part of the posed player model a cosmetic is attached to (see {@link CosmeticFeature}).
 * Model space: +Y up, +Z forward (the way the player faces), +X to the player's left, in blocks.
 */
public enum Anchor {
    /** The head part: origin at the neck pivot, turned and tilted with the head. The head spans y 0..0.5. */
    HEAD,
    /** The body part: origin at the neck pivot, leaning with the torso. The torso spans y -0.75..0, its back is at z -0.13. */
    BODY,
    /** The model root: origin at the feet, turned and tilted with the whole body. */
    FEET,
    /** The model root on players; in the world pass (pets) the feet, not rotated. */
    WORLD,
    /**
     * A held weapon (see {@link WeaponRenderer}): the grip at the origin, +Y along the handle toward the
     * blade or head, +X across it (axe heads point to -X), Z is the thickness.
     */
    HAND
}
