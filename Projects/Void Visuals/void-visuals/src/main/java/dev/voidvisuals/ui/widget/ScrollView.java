package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.anim.Spring;
import dev.voidvisuals.ui.anim.UiClock;
import net.minecraft.client.gui.DrawContext;

/**
 * Vertical scroll state with smooth, springy motion. Wheel input moves the target; the visible
 * offset follows it with critically damped smoothing, so fast wheel spins build up momentum and
 * settle without overshoot. A thin scrollbar fades in while scrolling or hovering.
 */
public final class ScrollView {
    private static final float WHEEL_STEP = 38f;

    private final Spring offset = new Spring(0f, 0.085f);
    private final Animation barAlpha = new Animation(0f, 220f, Easing.EASE_OUT_QUAD);
    private float content;
    private float viewport;
    private long lastFrame = dev.voidvisuals.ui.anim.UiClock.nanoTime();
    private long lastActivity;

    public void setSizes(float contentHeight, float viewportHeight) {
        this.content = contentHeight;
        this.viewport = viewportHeight;
        float max = maxScroll();
        if (offset.target() > max) {
            offset.setTarget(max);
        }
    }

    public float maxScroll() {
        return Math.max(0f, content - viewport);
    }

    public void scrollBy(double wheel) {
        float target = offset.target() - (float) wheel * WHEEL_STEP;
        offset.setTarget(Math.max(0f, Math.min(maxScroll(), target)));
        lastActivity = UiClock.nowMs();
    }

    /** Scrolls so the span [top, bottom] (in content units) is visible. */
    public void reveal(float top, float bottom) {
        float target = offset.target();
        if (top < target) {
            target = top;
        } else if (bottom > target + viewport) {
            target = bottom - viewport;
        }
        offset.setTarget(Math.max(0f, Math.min(maxScroll(), target)));
    }

    public void reset() {
        offset.snap(0f);
    }

    /** Advances the smoothing; call once per frame before reading {@link #offset()}. */
    public void update() {
        long now = dev.voidvisuals.ui.anim.UiClock.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        offset.update(dt);
    }

    public float offset() {
        return offset.get();
    }

    /** Draws the scrollbar along the right edge of the viewport. */
    public void renderBar(DrawContext ctx, float right, float top, boolean hovered) {
        if (maxScroll() <= 0.5f) {
            return;
        }
        boolean active = hovered || UiClock.nowMs() - lastActivity < 900L || Math.abs(offset.get() - offset.target()) > 0.5f;
        barAlpha.animateTo(active ? 1f : 0.25f);
        float trackH = viewport - 8f;
        float thumbH = Math.max(18f, trackH * viewport / content);
        float t = offset.get() / maxScroll();
        float thumbY = top + 4f + (trackH - thumbH) * Math.max(0f, Math.min(1f, t));
        Shapes.pushAlpha(barAlpha.get());
        Shapes.rect(ctx, right - 4f, thumbY, 2.5f, thumbH, 1.25f, 0x66FFFFFF);
        Shapes.popAlpha();
    }
}
