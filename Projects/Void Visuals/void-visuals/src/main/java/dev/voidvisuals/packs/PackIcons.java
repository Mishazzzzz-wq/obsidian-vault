package dev.voidvisuals.packs;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Generated pack.png icons for the built-in packs: three diagonal color bands. */
public final class PackIcons {
    private static final Map<String, byte[]> CACHE = new ConcurrentHashMap<>();

    private PackIcons() {
    }

    public static byte[] icon(PackDef d) {
        return CACHE.computeIfAbsent(d.id(), k -> draw(d.swatch()));
    }

    private static byte[] draw(int[] sw) {
        int n = 64;
        Img img = new Img(n, n);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float t = (x + y) / (float) (2 * n - 2);
                int c = t < 0.5f ? Grade.lerpRgb(sw[0], sw[1], t * 2f) : Grade.lerpRgb(sw[1], sw[2], (t - 0.5f) * 2f);
                boolean ring = x < 3 || y < 3 || x >= n - 3 || y >= n - 3;
                img.px[y * n + x] = ring ? 0xFF0E0E16 : c;
            }
        }
        return img.png();
    }
}
