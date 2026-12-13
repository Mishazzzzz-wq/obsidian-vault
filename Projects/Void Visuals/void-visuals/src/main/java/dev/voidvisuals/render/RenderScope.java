package dev.voidvisuals.render;

/**
 * Marks code that only produces visuals (frame rendering, weather particles and sounds). Time and
 * weather overrides apply only inside this scope, so client-side gameplay checks that read the
 * time or rain (for example trident riptide prediction) always see the real server values.
 */
public final class RenderScope {
    private static int depth;

    private RenderScope() {
    }

    public static void enter() {
        depth++;
    }

    public static void exit() {
        if (depth > 0) {
            depth--;
        }
    }

    public static boolean active() {
        return depth > 0;
    }
}
