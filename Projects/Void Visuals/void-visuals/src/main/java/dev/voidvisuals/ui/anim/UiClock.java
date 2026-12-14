package dev.voidvisuals.ui.anim;

/**
 * Monotonic millisecond clock for UI animation plus the global speed multiplier.
 * A speed of 2.0 makes every animation twice as fast; 0 disables animation (instant).
 */
public final class UiClock {
    private static final long ORIGIN = System.nanoTime();
    /**
     * Dev only ({@code -PdevTimeScale}): slows every UI and cosmetic animation clock, so footage
     * recorded with software rendering can be sped back up into smooth video. Always 1 in normal play.
     */
    private static final double DILATION = parseScale(System.getProperty("voidvisuals.devTimeScale"));
    private static float speed = 1f;

    private UiClock() {
    }

    private static double parseScale(String value) {
        if (value == null) {
            return 1.0;
        }
        try {
            return Math.max(0.05, Math.min(1.0, Double.parseDouble(value)));
        } catch (NumberFormatException ex) {
            return 1.0;
        }
    }

    /** {@link System#nanoTime()} for animation code (slowed only by the dev time scale). */
    public static long nanoTime() {
        long now = System.nanoTime();
        return DILATION == 1.0 ? now : ORIGIN + (long) ((now - ORIGIN) * DILATION);
    }

    public static long nowMs() {
        return (nanoTime() - ORIGIN) / 1_000_000L;
    }

    public static float nowSeconds() {
        return (nanoTime() - ORIGIN) / 1_000_000_000f;
    }

    public static void setSpeed(float value) {
        speed = Math.max(0f, value);
    }

    /** Multiplier applied to durations: 1 / speed, or 0 when animations are off. */
    public static float durationScale() {
        return speed <= 0.01f ? 0f : 1f / speed;
    }
}
