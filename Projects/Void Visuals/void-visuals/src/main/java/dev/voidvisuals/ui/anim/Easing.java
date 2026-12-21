package dev.voidvisuals.ui.anim;

/** Standard easing curves. Every function maps t in [0, 1] to [0, 1] (back/elastic may overshoot). */
@FunctionalInterface
public interface Easing {
    float apply(float t);

    Easing LINEAR = t -> t;
    Easing EASE_IN_QUAD = t -> t * t;
    Easing EASE_OUT_QUAD = t -> 1f - (1f - t) * (1f - t);
    Easing EASE_IN_OUT_QUAD = t -> t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
    Easing EASE_IN_CUBIC = t -> t * t * t;
    Easing EASE_OUT_CUBIC = t -> {
        float u = 1f - t;
        return 1f - u * u * u;
    };
    Easing EASE_IN_OUT_CUBIC = t -> t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
    Easing EASE_OUT_QUART = t -> {
        float u = 1f - t;
        return 1f - u * u * u * u;
    };
    Easing EASE_OUT_QUINT = t -> {
        float u = 1f - t;
        return 1f - u * u * u * u * u;
    };
    Easing EASE_OUT_EXPO = t -> t >= 1f ? 1f : 1f - (float) Math.pow(2f, -10f * t);
    Easing EASE_OUT_BACK = t -> {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float u = t - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    };
    Easing EASE_IN_OUT_SINE = t -> -((float) Math.cos(Math.PI * t) - 1f) / 2f;
}
