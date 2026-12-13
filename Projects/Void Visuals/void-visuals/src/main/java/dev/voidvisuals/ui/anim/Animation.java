package dev.voidvisuals.ui.anim;

/**
 * A float that eases from its current value to a target over a fixed duration.
 * Retargeting mid-flight starts a new tween from the current (already eased) value,
 * so interrupted animations never jump. Time comes from {@link UiClock}, and the
 * duration is scaled by the global animation-speed setting.
 */
public final class Animation {
    private final float baseDurationMs;
    private final Easing easing;
    private float start;
    private float target;
    private long startTime;
    private boolean running;

    public Animation(float initial, float durationMs, Easing easing) {
        this.start = initial;
        this.target = initial;
        this.baseDurationMs = durationMs;
        this.easing = easing;
    }

    /** Starts easing toward {@code value} unless already heading there. */
    public void animateTo(float value) {
        if (value == target) {
            return;
        }
        this.start = get();
        this.target = value;
        this.startTime = UiClock.nowMs();
        this.running = true;
    }

    /** Jumps straight to a value with no animation. */
    public void snap(float value) {
        this.start = value;
        this.target = value;
        this.running = false;
    }

    public float target() {
        return target;
    }

    public boolean isRunning() {
        return running && progress() < 1f;
    }

    private float progress() {
        float duration = baseDurationMs * UiClock.durationScale();
        if (duration <= 0f) {
            return 1f;
        }
        float t = (UiClock.nowMs() - startTime) / duration;
        return t >= 1f ? 1f : Math.max(t, 0f);
    }

    /** Current eased value. Cheap: no allocation. */
    public float get() {
        if (!running) {
            return target;
        }
        float p = progress();
        if (p >= 1f) {
            running = false;
            start = target;
            return target;
        }
        return start + (target - start) * easing.apply(p);
    }
}
