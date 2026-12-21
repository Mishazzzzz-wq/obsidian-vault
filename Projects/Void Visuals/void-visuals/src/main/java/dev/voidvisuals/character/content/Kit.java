package dev.voidvisuals.character.content;

/** Small math helpers for the built-in characters. */
final class Kit {
    private Kit() {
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
