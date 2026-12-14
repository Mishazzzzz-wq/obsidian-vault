package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.anim.Spring;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.math.BigDecimal;

/**
 * Horizontal slider bound to a {@link NumberSetting}. Values snap to the setting's step; the knob
 * glides to the snapped position instead of jumping. The formatted value is drawn by the row.
 */
public final class SliderControl extends Widget {
    private static final float TRACK = 4f;
    private static final float KNOB = 5.5f;

    private final NumberSetting setting;
    private final Spring position;
    private final Animation hover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
    private final Animation grab = new Animation(0f, 120f, Easing.EASE_OUT_CUBIC);
    private boolean dragging;
    private long lastFrame = dev.voidvisuals.ui.anim.UiClock.nanoTime();

    public SliderControl(NumberSetting setting) {
        this.setting = setting;
        this.position = new Spring(setting.fraction(), 0.06f);
    }

    /** Formats the value with as many decimals as the step needs (step 0.05 shows "0.70"). */
    public static String format(NumberSetting setting) {
        if (setting.zeroLabel() != null && setting.get() == 0d) {
            return setting.zeroLabel();
        }
        int decimals = Math.max(0, BigDecimal.valueOf(setting.step()).stripTrailingZeros().scale());
        decimals = Math.min(decimals, 3);
        return String.format(java.util.Locale.ROOT, "%." + decimals + "f", setting.get()) + setting.suffix();
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        long now = dev.voidvisuals.ui.anim.UiClock.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1_000_000_000f);
        lastFrame = now;
        position.setTarget(setting.fraction());
        float f = dragging ? setting.fraction() : position.update(dt);
        if (dragging) {
            position.snap(f);
        }
        hover.animateTo(isMouseOver(mouseX, mouseY) || dragging ? 1f : 0f);
        grab.animateTo(dragging ? 1f : 0f);

        float cy = y + height * 0.5f;
        float left = x + KNOB;
        float span = width - KNOB * 2f;
        Shapes.rect(ctx, x, cy - TRACK * 0.5f, width, TRACK, TRACK * 0.5f, Theme.TRACK_OFF);
        float fill = KNOB + span * f;
        Shapes.rect(ctx, x, cy - TRACK * 0.5f, fill, TRACK, TRACK * 0.5f, Theme.accent());
        float kx = left + span * f;
        float r = KNOB + hover.get() * 0.6f - grab.get() * 0.4f;
        if (hover.get() > 0f) {
            Shapes.circle(ctx, kx, cy, r + 4f * hover.get(), ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 0x33), hover.get()));
        }
        Shapes.shadow(ctx, kx - r, cy - r + 0.8f, r * 2f, r * 2f, r, 2f, 0x66000000);
        Shapes.circle(ctx, kx, cy, r, 0xFFFFFFFF);
    }

    @Override
    public boolean isMouseOver(float mouseX, float mouseY) {
        return mouseX >= x - 3f && mouseX < x + width + 3f && mouseY >= y - 4f && mouseY < y + height + 4f;
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button == 0 && isMouseOver(mouseX, mouseY)) {
            dragging = true;
            update(mouseX);
            return true;
        }
        return false;
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        if (dragging) {
            update(mouseX);
        }
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        dragging = false;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        return false;
    }

    private void update(float mouseX) {
        float span = width - KNOB * 2f;
        setting.setFraction((mouseX - x - KNOB) / span);
    }
}
