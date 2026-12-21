package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** Segmented control (Theme | Custom | Rainbow). The highlight slides to the selected segment. */
public final class SegmentedControl extends Widget {
    public static final float HEIGHT = 20f;
    private static final FontStyle FONT = FontStyle.SMALL_MEDIUM;
    private static final float SEGMENT_PAD = 10f;

    private final ModeSetting setting;
    private final Animation slide;
    private final Animation hoverIndex = new Animation(-1f, 100f, Easing.EASE_OUT_QUAD);

    public SegmentedControl(ModeSetting setting) {
        this.setting = setting;
        this.slide = new Animation(setting.index(), 200f, Easing.EASE_OUT_CUBIC);
    }

    public ModeSetting setting() {
        return setting;
    }

    /** Width needed to show every label comfortably. */
    public static float preferredWidth(ModeSetting setting) {
        float widest = 0f;
        for (String mode : setting.modes()) {
            widest = Math.max(widest, TextDraw.width(mode, FONT));
        }
        return (widest + SEGMENT_PAD * 2f) * setting.modes().size() + 4f;
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        List<String> modes = setting.modes();
        int count = modes.size();
        slide.animateTo(setting.index());
        Shapes.rect(ctx, x, y, width, height, 7f, Theme.CONTROL);
        Shapes.outline(ctx, x, y, width, height, 7f, 1f, Theme.CONTROL_BORDER);
        float seg = (width - 4f) / count;
        int hovered = isMouseOver(mouseX, mouseY) ? Math.min(count - 1, (int) ((mouseX - x - 2f) / seg)) : -1;
        float hx = x + 2f + slide.get() * seg;
        Shapes.shadow(ctx, hx, y + 2.5f, seg, height - 4f, 5.5f, 2f, 0x44000000);
        Shapes.rect(ctx, hx, y + 2f, seg, height - 4f, 5.5f, Theme.CONTROL_ACTIVE);
        Shapes.rect(ctx, hx, y + 2f, seg, height - 4f, 5.5f, ColorUtil.withAlpha(Theme.accent(), 0x30));
        float baseline = TextDraw.centerBaseline(FONT, y + height * 0.5f);
        for (int i = 0; i < count; i++) {
            float cx = x + 2f + seg * i + seg * 0.5f;
            boolean selected = i == setting.index();
            int color = selected ? Theme.TEXT : (i == hovered ? 0xFFC8C8D0 : Theme.SUBTEXT);
            String label = TextDraw.ellipsize(modes.get(i), FONT, seg - 6f);
            TextDraw.drawCentered(ctx, label, FONT, cx, baseline, color);
        }
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button != 0 || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        int count = setting.modes().size();
        float seg = (width - 4f) / count;
        int index = Math.max(0, Math.min(count - 1, (int) ((mouseX - x - 2f) / seg)));
        setting.set(setting.modes().get(index));
        return true;
    }
}
