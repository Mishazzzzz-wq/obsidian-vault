package dev.voidvisuals.packs;

import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.texture.NativeImage;

/** A plain ARGB pixel buffer for texture processing off the render thread. */
public final class Img {
    public final int w;
    public final int h;
    public final int[] px;

    public Img(int w, int h) {
        this.w = w;
        this.h = h;
        this.px = new int[w * h];
    }

    public static Img read(InputStream in) throws IOException {
        try (NativeImage n = NativeImage.read(in)) {
            Img img = new Img(n.getWidth(), n.getHeight());
            for (int y = 0; y < img.h; y++) {
                for (int x = 0; x < img.w; x++) {
                    img.px[y * img.w + x] = n.getColorArgb(x, y);
                }
            }
            return img;
        }
    }

    public byte[] png() {
        return Png.encode(this);
    }

    public int get(int x, int y) {
        return px[y * w + x];
    }

    /** Recolors every pixel through the grade (alpha kept). */
    public Img grade(Grade g) {
        if (g == null || g.isIdentity()) {
            return this;
        }
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            if ((c >>> 24) != 0) {
                px[i] = g.apply(c);
            }
        }
        return this;
    }

    /**
     * Scales the content of each square frame by {@code s} (nearest neighbour), anchored at a
     * point given as a fraction of the frame (0,1 = bottom-left; 0.5,0.5 = center).
     */
    public Img shrink(float s, float ax, float ay) {
        int frame = Math.min(w, h);
        int frames = Math.max(1, h / frame);
        int[] out = new int[px.length];
        float cx = ax * frame;
        float cy = ay * frame;
        for (int f = 0; f < frames; f++) {
            int oy = f * frame;
            for (int y = 0; y < frame; y++) {
                for (int x = 0; x < w; x++) {
                    int sx = (int) Math.floor(cx + (x + 0.5f - cx) / s);
                    int sy = (int) Math.floor(cy + (y + 0.5f - cy) / s);
                    if (sx >= 0 && sx < w && sy >= 0 && sy < frame) {
                        out[(oy + y) * w + x] = px[(oy + sy) * w + sx];
                    }
                }
            }
        }
        System.arraycopy(out, 0, px, 0, px.length);
        return this;
    }

    /** Draws a 1 px outline of {@code color} on transparent pixels touching opaque ones. */
    public Img outline(int color) {
        int[] src = px.clone();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if ((src[y * w + x] >>> 24) > 16) {
                    continue;
                }
                if (opaque(src, x - 1, y) || opaque(src, x + 1, y) || opaque(src, x, y - 1) || opaque(src, x, y + 1)) {
                    px[y * w + x] = color;
                }
            }
        }
        return this;
    }

    private boolean opaque(int[] src, int x, int y) {
        return x >= 0 && y >= 0 && x < w && y < h && (src[y * w + x] >>> 24) > 128;
    }

    /** Multiplies alpha and blends toward a color (for glassy GUI sprites). */
    public Img glass(float alpha, int toward, float amount) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = c >>> 24;
            if (a == 0) {
                continue;
            }
            int rgb = Grade.lerpRgb(c, toward, amount);
            px[i] = Math.round(a * alpha) << 24 | (rgb & 0xFFFFFF);
        }
        return this;
    }

    /** Raises alpha of visible pixels (makes faint particles easier to see). */
    public Img boostAlpha(float k) {
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = c >>> 24;
            if (a != 0) {
                px[i] = Math.min(255, Math.round(a * k)) << 24 | (c & 0xFFFFFF);
            }
        }
        return this;
    }
}
