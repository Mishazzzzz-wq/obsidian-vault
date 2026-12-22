package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** iOS-style switch: the knob slides and the track fills with the accent color. */
public final class ToggleSwitch extends Widget {
    public static final float WIDTH = 26f;
    public static final float HEIGHT = 15f;

    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;
    private final Animation knob;
    private final Animation hover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);

    public ToggleSwitch(BooleanSupplier getter, Consumer<Boolean> setter) {
        this.getter = getter;
        this.setter = setter;
        this.knob = new Animation(getter.getAsBoolean() ? 1f : 0f, 170f, Easing.EASE_OUT_CUBIC);
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        knob.animateTo(getter.getAsBoolean() ? 1f : 0f);
        hover.animateTo(isMouseOver(mouseX, mouseY) ? 1f : 0f);
        float t = knob.get();
        int off = ColorUtil.lerp(Theme.TRACK_OFF, 0xFF403929, hover.get());
        int track = ColorUtil.lerp(off, Theme.accent(), t);
        Shapes.rect(ctx, x, y, width, height, Theme.PILL_RADIUS, track);
        float r = height * 0.5f - 2f;
        float cx = x + 2f + r + (width - 4f - r * 2f) * t;
        float cy = y + height * 0.5f;
        Shapes.shadow(ctx, cx - r, cy - r + 0.6f, r * 2f, r * 2f, r, 1.6f, 0x55000000);
        Shapes.circle(ctx, cx, cy, r, 0xFFFFFFFF);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button == 0 && isMouseOver(mouseX, mouseY)) {
            setter.accept(!getter.getAsBoolean());
            return true;
        }
        return false;
    }
}
