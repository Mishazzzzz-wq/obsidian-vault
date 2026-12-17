package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.function.Supplier;

/** Rounded text button. Styles: neutral, accent (filled) and danger (red text). */
public final class PillButton extends Widget {
    public enum Kind { NEUTRAL, ACCENT, DANGER }

    public static final float HEIGHT = 20f;
    private static final FontStyle FONT = FontStyle.SMALL_MEDIUM;
    private static final float PAD = 10f;

    private final Supplier<String> label;
    private final Kind kind;
    private final Runnable action;
    private final Animation hover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
    private final Animation press = new Animation(0f, 90f, Easing.EASE_OUT_QUAD);
    private boolean pressed;

    public PillButton(String label, Kind kind, Runnable action) {
        this(() -> label, kind, action);
    }

    public PillButton(Supplier<String> label, Kind kind, Runnable action) {
        this.label = label;
        this.kind = kind;
        this.action = action;
    }

    public float preferredWidth() {
        return TextDraw.width(label.get(), FONT) + PAD * 2f;
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        hover.animateTo(isMouseOver(mouseX, mouseY) ? 1f : 0f);
        press.animateTo(pressed ? 1f : 0f);
        float h = hover.get();
        int bg;
        int text;
        switch (kind) {
            case ACCENT -> {
                bg = ColorUtil.lerp(Theme.accent(), ColorUtil.lerp(Theme.accent(), 0xFFFFFFFF, 0.18f), h);
                text = Theme.onAccent();
            }
            case DANGER -> {
                bg = ColorUtil.lerp(Theme.CONTROL, 0xFF3A1E22, h);
                text = Theme.DANGER;
            }
            default -> {
                bg = ColorUtil.lerp(Theme.CONTROL, Theme.CONTROL_HOVER, h);
                text = ColorUtil.lerp(0xFFD8D8DE, Theme.TEXT, h);
            }
        }
        float inset = press.get() * 0.6f;
        float bx = x + inset;
        float by = y + inset;
        float bw = width - inset * 2f;
        float bh = height - inset * 2f;
        Shapes.rect(ctx, bx, by, bw, bh, Theme.PILL_RADIUS, bg);
        if (kind != Kind.ACCENT) {
            Shapes.outline(ctx, bx, by, bw, bh, Theme.PILL_RADIUS, 1f, Theme.CONTROL_BORDER);
        }
        String s = TextDraw.ellipsize(label.get(), FONT, width - PAD * 2f);
        TextDraw.drawCentered(ctx, s, FONT, x + width * 0.5f, TextDraw.centerBaseline(FONT, y + height * 0.5f), text);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button == 0 && isMouseOver(mouseX, mouseY)) {
            pressed = true;
            return true;
        }
        return false;
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        if (pressed && isMouseOver(mouseX, mouseY)) {
            action.run();
        }
        pressed = false;
    }
}
