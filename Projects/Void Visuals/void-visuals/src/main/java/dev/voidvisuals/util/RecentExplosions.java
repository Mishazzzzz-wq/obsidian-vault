package dev.voidvisuals.util;

import dev.voidvisuals.event.Events;

/**
 * Remembers the last few explosions (position, radius, source) so particle filters can tell
 * which explosion a smoke or blast particle belongs to.
 */
public final class RecentExplosions {
    private static final int MAX = 8;
    private static final long LIFETIME_MS = 3000L;
    private static final double[] X = new double[MAX];
    private static final double[] Y = new double[MAX];
    private static final double[] Z = new double[MAX];
    private static final float[] R = new float[MAX];
    private static final Events.Explosion.Source[] SOURCE = new Events.Explosion.Source[MAX];
    private static final long[] AT = new long[MAX];
    private static int next;

    private RecentExplosions() {
    }

    public static void record(double x, double y, double z, float radius, Events.Explosion.Source source) {
        int i = next;
        next = (next + 1) % MAX;
        X[i] = x;
        Y[i] = y;
        Z[i] = z;
        R[i] = radius;
        SOURCE[i] = source;
        AT[i] = System.currentTimeMillis();
    }

    /** The source of a recent explosion covering this point, or null. */
    public static Events.Explosion.Source sourceAt(double x, double y, double z) {
        long now = System.currentTimeMillis();
        for (int i = 0; i < MAX; i++) {
            if (SOURCE[i] == null || now - AT[i] > LIFETIME_MS) {
                continue;
            }
            double reach = R[i] * 2.0 + 2.0;
            double dx = x - X[i];
            double dy = y - Y[i];
            double dz = z - Z[i];
            if (dx * dx + dy * dy + dz * dz <= reach * reach) {
                return SOURCE[i];
            }
        }
        return null;
    }
}
