package dev.voidvisuals.render.world;

/** A snapshot of how one shockwave looks. Filled from the Shockwave module's settings at spawn time. */
public final class ShockwaveStyle {
    public static final int RING = 0;
    public static final int DISK = 1;
    public static final int SPHERE = 2;
    public static final int DOUBLE_RING = 3;

    public int shape = RING;
    public int colorStart = 0xFFFFFFFF;
    public int colorEnd = 0xFF8B7CFF;
    public boolean rainbow;
    public float radius = 4f;
    /** Expansion speed in blocks per second. */
    public float speed = 9f;
    public float thickness = 0.35f;
    /** Exponent for the alpha fade: 1 linear, higher fades sooner. */
    public float fadeCurve = 1.6f;
    public boolean glow = true;
    public boolean followGround = true;
    /** Screen-space ripple strength (0 = none). */
    public float ripple;

    public ShockwaveStyle copyFrom(ShockwaveStyle other) {
        shape = other.shape;
        colorStart = other.colorStart;
        colorEnd = other.colorEnd;
        rainbow = other.rainbow;
        radius = other.radius;
        speed = other.speed;
        thickness = other.thickness;
        fadeCurve = other.fadeCurve;
        glow = other.glow;
        followGround = other.followGround;
        ripple = other.ripple;
        return this;
    }
}
