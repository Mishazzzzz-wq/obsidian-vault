package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * "‹ Galaxy ›" cycler. Clicking an arrow (or the left/right half) steps through the options; the
 * label slides in from the direction of travel.
 */
public final class CyclerControl extends Widget {
    public static final float HEIGHT = 20f;
    private static final FontStyle FONT = FontStyle.SMALL_MEDIUM;
    private static final float ARROW = 18f;

    private final List<String> options;
    private final IntSupplier getter;
    private final IntConsumer setter;
    private final Animation slide = new Animation(0f, 200f, Easing.EASE_OUT_CUBIC);
    private final Animation hoverLeft = new Animation(0f, 100f, Easing.EASE_OUT_QUAD);
    private final Animation hoverRight = new Animation(0f, 100f, Easing.EASE_OUT_QUAD);
    private int shown;
    private int previous = -1;
    private int direction = 1;

    public CyclerControl(List<String> options, IntSupplier getter, IntConsumer setter) {
        this.options = options;
        this.getter = getter;
        this.setter = setter;
        this.shown = getter.getAsInt();
    }

    public List<String> options() {
        return options;
    }

    public static float preferredWidth(List<String> options) {
        float widest = 0f;
        for (String option : options) {
            widest = Math.max(widest, TextDraw.width(option, FONT));
        }
        return widest + ARROW * 2f + 12f;
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        int current = getter.getAsInt();
        if (current != shown) {
            previous = shown;
            shown = current;
            slide.snap(0f);
            slide.animateTo(1f);
        }
        boolean over = isMouseOver(mouseX, mouseY);
        hoverLeft.animateTo(over && mouseX < x + width * 0.5f ? 1f : 0f);
        hoverRight.animateTo(over && mouseX >= x + width * 0.5f ? 1f : 0f);

        Shapes.rect(ctx, x, y, width, height, 7f, Theme.CONTROL);
        Shapes.outline(ctx, x, y, width, height, 7f, 1f, Theme.CONTROL_BORDER);
        float cy = y + height * 0.5f;
        int leftColor = ColorUtil.lerp(Theme.SUBTEXT, Theme.TEXT, hoverLeft.get());
        int rightColor = ColorUtil.lerp(Theme.SUBTEXT, Theme.TEXT, hoverRight.get());
        float arrowBase = TextDraw.centerBaseline(FONT, cy);
        TextDraw.drawCentered(ctx, "<", FONT, x + ARROW * 0.5f + 2f, arrowBase, leftColor);
        TextDraw.drawCentered(ctx, ">", FONT, x + width - ARROW * 0.5f - 2f, arrowBase, rightColor);

        float baseline = TextDraw.centerBaseline(FONT, cy);
        float textCenter = x + width * 0.5f;
        float area = width - ARROW * 2f - 4f;
        ctx.enableScissor((int) (x + ARROW), (int) y, (int) Math.ceil(x + width - ARROW), (int) Math.ceil(y + height));
        float t = slide.get();
        if (previous >= 0 && t < 1f) {
            float offset = 14f * t * direction;
            Shapes.pushAlpha(1f - t);
            TextDraw.drawCentered(ctx, TextDraw.ellipsize(label(previous), FONT, area), FONT, textCenter - offset, baseline, Theme.TEXT);
            Shapes.popAlpha();
            Shapes.pushAlpha(t);
            TextDraw.drawCentered(ctx, TextDraw.ellipsize(label(shown), FONT, area), FONT, textCenter + 14f * (1f - t) * direction, baseline, Theme.TEXT);
            Shapes.popAlpha();
        } else {
            TextDraw.drawCentered(ctx, TextDraw.ellipsize(label(shown), FONT, area), FONT, textCenter, baseline, Theme.TEXT);
        }
        ctx.disableScissor();
    }

    private String label(int index) {
        return index >= 0 && index < options.size() ? options.get(index) : "";
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!isMouseOver(mouseX, mouseY) || (button != 0 && button != 1)) {
            return false;
        }
        boolean forward = button == 1 || mouseX >= x + width * 0.5f;
        direction = forward ? 1 : -1;
        int next = Math.floorMod(getter.getAsInt() + direction, options.size());
        setter.accept(next);
        return true;
    }
}
