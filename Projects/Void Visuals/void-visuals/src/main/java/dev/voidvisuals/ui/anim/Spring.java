package dev.voidvisuals.ui.anim;

/**
 * Critically damped smoothing toward a moving target, used for scroll momentum and
 * drag-follow motion where a fixed-duration tween would feel stiff.
 * Call {@link #update(float)} once per frame with the elapsed seconds.
 */
public final class Spring {
    private float value;
    private float velocity;
    private float target;
    private final float smoothTime;

    public Spring(float initial, float smoothTimeSeconds) {
        this.value = initial;
        this.target = initial;
        this.smoothTime = Math.max(0.0001f, smoothTimeSeconds);
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public float target() {
        return target;
    }

    public void snap(float v) {
        value = v;
        target = v;
        velocity = 0f;
    }

    public float get() {
        return value;
    }

    /** Game Programming Gems 4 "SmoothDamp" integration, stable for any frame time. */
    public float update(float dt) {
        float scale = UiClock.durationScale();
        if (scale == 0f) {
            snap(target);
            return value;
        }
        float omega = 2f / (smoothTime * scale);
        float x = omega * dt;
        float exp = 1f / (1f + x + 0.48f * x * x + 0.235f * x * x * x);
        float change = value - target;
        float temp = (velocity + omega * change) * dt;
        velocity = (velocity - omega * temp) * exp;
        value = target + (change + temp) * exp;
        if (Math.abs(value - target) < 0.01f && Math.abs(velocity) < 0.01f) {
            value = target;
            velocity = 0f;
        }
        return value;
    }
}
