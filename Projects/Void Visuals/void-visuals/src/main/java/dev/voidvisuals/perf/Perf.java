package dev.voidvisuals.perf;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Debug profiler: time spent per module and per render system, averaged over recent frames and
 * shown as an overlay (Settings → Debug Overlay). When the overlay is off, {@link #on} is false and
 * every probe is a single boolean check.
 */
public final class Perf {
    public static volatile boolean on;

    private static final int MAX = 64;
    private static final String[] LABEL = new String[MAX];
    private static final long[] FRAME_NS = new long[MAX];
    private static final float[] AVG_MS = new float[MAX];
    private static final Map<String, Integer> IDS = new HashMap<>();
    private static int count;
    private static long lastFrame;
    private static float frameMs;
    private static final int[] ORDER = new int[MAX];

    private Perf() {
    }

    /** A stable id for a label (call once and keep it). */
    public static synchronized int id(String label) {
        Integer id = IDS.get(label);
        if (id != null) {
            return id;
        }
        if (count >= MAX) {
            return MAX - 1;
        }
        LABEL[count] = label;
        IDS.put(label, count);
        return count++;
    }

    public static long start() {
        return on ? System.nanoTime() : 0L;
    }

    public static void end(int id, long start) {
        if (start != 0L) {
            FRAME_NS[id] += System.nanoTime() - start;
        }
    }

    /** Called once per frame from the HUD pass: folds this frame's times into the averages. */
    public static void frame() {
        if (!on) {
            return;
        }
        long now = System.nanoTime();
        if (lastFrame != 0L) {
            frameMs = frameMs * 0.9f + (now - lastFrame) / 1_000_000f * 0.1f;
        }
        lastFrame = now;
        for (int i = 0; i < count; i++) {
            AVG_MS[i] = AVG_MS[i] * 0.9f + FRAME_NS[i] / 1_000_000f * 0.1f;
            FRAME_NS[i] = 0L;
        }
    }

    public static void render(DrawContext ctx) {
        if (!on) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        TextDraw.setPixelScale((float) mc.getWindow().getScaleFactor());
        // Sort ids by time, highest first (insertion sort; at most 64 entries).
        int n = 0;
        for (int i = 0; i < count; i++) {
            if (AVG_MS[i] >= 0.005f) {
                ORDER[n++] = i;
            }
        }
        for (int i = 1; i < n; i++) {
            int v = ORDER[i];
            int j = i - 1;
            while (j >= 0 && AVG_MS[ORDER[j]] < AVG_MS[v]) {
                ORDER[j + 1] = ORDER[j];
                j--;
            }
            ORDER[j + 1] = v;
        }
        int rows = Math.min(n, 14);
        FontStyle f = FontStyle.SMALL;
        float w = 170f;
        float h = 30f + rows * 11f;
        float x = 6f;
        float y = 6f;
        Shapes.rect(ctx, x, y, w, h, 6f, 0xCC101014);
        float total = 0f;
        for (int i = 0; i < count; i++) {
            total += AVG_MS[i];
        }
        TextDraw.draw(ctx, String.format(Locale.ROOT, "Void Visuals · %d fps · %.2f ms", mc.getCurrentFps(), frameMs),
                FontStyle.SMALL_MEDIUM, x + 6f, y + 12f, Theme.TEXT);
        TextDraw.draw(ctx, String.format(Locale.ROOT, "Mod total %.2f ms per frame", total), f, x + 6f, y + 23f, Theme.SUBTEXT);
        for (int r = 0; r < rows; r++) {
            int i = ORDER[r];
            float ry = y + 35f + r * 11f;
            TextDraw.draw(ctx, TextDraw.ellipsize(LABEL[i], f, w - 60f), f, x + 6f, ry, Theme.TEXT);
            String ms = String.format(Locale.ROOT, "%.2f ms", AVG_MS[i]);
            TextDraw.draw(ctx, ms, f, x + w - 6f - TextDraw.width(ms, f), ry, AVG_MS[i] > 1f ? 0xFFFF7A6B : Theme.SUBTEXT);
        }
    }
}
