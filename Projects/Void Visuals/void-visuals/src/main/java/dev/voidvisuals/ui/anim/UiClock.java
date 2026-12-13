package dev.voidvisuals.ui.anim;

/**
 * Monotonic millisecond clock for UI animation plus the global speed multiplier.
 * A speed of 2.0 makes every animation twice as fast; 0 disables animation (instant).
 */
public final class UiClock {
    private static final long ORIGIN = System.nanoTime();
    private static float speed = 1f;

    private UiClock() {
    }

    public static long nowMs() {
        return (System.nanoTime() - ORIGIN) / 1_000_000L;
    }

    public static float nowSeconds() {
        return (System.nanoTime() - ORIGIN) / 1_000_000_000f;
    }

    public static void setSpeed(float value) {
        speed = Math.max(0f, value);
    }

    /** Multiplier applied to durations: 1 / speed, or 0 when animations are off. */
    public static float durationScale() {
        return speed <= 0.01f ? 0f : 1f / speed;
    }
}
