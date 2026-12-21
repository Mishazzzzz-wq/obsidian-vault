package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Material;
import dev.voidvisuals.cosmetic.Style;

/** Small helpers shared by the content classes. */
final class Kit {
    private Kit() {
    }

    static Style style(Material m, int primary, int secondary, int accent) {
        return new Style().colors(m, primary, secondary, accent);
    }

    static float wave(float t) {
        return (float) Math.sin(t);
    }

    static float fract(float v) {
        return v - (float) Math.floor(v);
    }

    /** Stable pseudo-random 0..1 from an integer seed. */
    static float rand(int seed) {
        int x = seed * 0x9E3779B1;
        x ^= x >>> 15;
        x *= 0x85EBCA77;
        x ^= x >>> 13;
        return (x & 0xFFFFFF) / (float) 0x1000000;
    }
}
