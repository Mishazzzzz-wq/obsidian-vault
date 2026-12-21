package dev.voidvisuals.cosmetic;

import dev.voidvisuals.VoidVisuals;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.texture.NativeImage;

import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PNG capes dropped into config/voidvisuals/capes/. Each image is sampled once into a small color
 * grid, which the cape mesh draws as colored cells (no GPU texture needed). Standard 64x32 cape
 * textures are cropped to their front panel.
 */
public final class CapeImages {
    public static final int COLS = 12;
    public static final int ROWS = 18;
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("capes");
    private static final Map<String, int[]> CACHE = new HashMap<>();
    private static List<Path> files = List.of();
    private static long lastScan;

    private CapeImages() {
    }

    public static Path directory() {
        return DIR;
    }

    /** The image files, rescanned at most every 3 seconds. */
    public static List<Path> files() {
        long now = System.currentTimeMillis();
        if (now - lastScan > 3000L) {
            lastScan = now;
            List<Path> found = new ArrayList<>();
            try {
                Files.createDirectories(DIR);
                try (DirectoryStream<Path> ds = Files.newDirectoryStream(DIR, "*.png")) {
                    ds.forEach(found::add);
                }
            } catch (Exception e) {
                VoidVisuals.LOGGER.debug("Cape folder scan failed", e);
            }
            found.sort(null);
            files = found;
        }
        return files;
    }

    /** Sampled colors (COLS x ROWS, row-major) of the variant-th image, or null when there is none. */
    public static int[] grid(int variant) {
        List<Path> list = files();
        if (list.isEmpty()) {
            return null;
        }
        Path file = list.get(Math.floorMod(variant, list.size()));
        String key = file.toString();
        int[] cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        int[] grid = new int[COLS * ROWS];
        try (InputStream in = Files.newInputStream(file); NativeImage img = NativeImage.read(in)) {
            int w = img.getWidth();
            int h = img.getHeight();
            int x0 = 0;
            int y0 = 0;
            int cw = w;
            int ch = h;
            if (w == h * 2) {
                // Vanilla cape layout: the front panel is 10x16 at (1, 1) on a 64x32 grid.
                float px = w / 64f;
                x0 = Math.round(px);
                y0 = Math.round(px);
                cw = Math.round(10 * px);
                ch = Math.round(16 * px);
            }
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int sx = x0 + Math.min(cw - 1, (int) ((c + 0.5f) / COLS * cw));
                    int sy = y0 + Math.min(ch - 1, (int) ((r + 0.5f) / ROWS * ch));
                    grid[r * COLS + c] = img.getColorArgb(sx, sy);
                }
            }
        } catch (Exception e) {
            VoidVisuals.LOGGER.warn("Could not read cape image {}", file.getFileName(), e);
            for (int i = 0; i < grid.length; i++) {
                grid[i] = 0xFF2A2A31;
            }
        }
        CACHE.put(key, grid);
        return grid;
    }

    public static String name(int variant) {
        List<Path> list = files();
        return list.isEmpty() ? "No images" : list.get(Math.floorMod(variant, list.size())).getFileName().toString();
    }
}
