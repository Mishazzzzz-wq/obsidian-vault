package dev.voidvisuals.ui;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

/**
 * Left navigation column: brand mark, one row per {@link Section}, and an active pill that slides
 * between rows. Collapses to icons only (with hover tooltips) when the panel is narrow.
 */
public final class Sidebar {
    public static final float WIDE = 128f;
    public static final float NARROW = 44f;
    private static final float ROW = 26f;
    private static final float TOP = 52f;

    private final VVScreen screen;
    private final Animation pillY = new Animation(0f, 220f, Easing.EASE_OUT_CUBIC);
    private final Animation[] hover = new Animation[Section.values().length];
    private boolean pillPlaced;
    private float width = WIDE;

    Sidebar(VVScreen screen) {
        this.screen = screen;
        for (int i = 0; i < hover.length; i++) {
            hover[i] = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
        }
    }

    public float width() {
        return width;
    }

    void layout(float panelWidth) {
        width = panelWidth < 560f ? NARROW : WIDE;
    }

    private boolean narrow() {
        return width <= NARROW + 0.5f;
    }

    private float rowY(int i) {
        return TOP + 8f + i * (ROW + 3f);
    }

    void render(DrawContext ctx, float panelWidth, float panelHeight, Section active, float mouseX, float mouseY) {
        // Slightly darker column with a hairline divider.
        Shapes.slice(ctx, 0f, 0f, panelWidth, panelHeight, Theme.PANEL_RADIUS, 0f, width, 0x40000000, 0x40000000);
        Shapes.rect(ctx, width - 1f, 10f, 1f, panelHeight - 20f, 0f, Theme.HAIRLINE);

        int accent = Theme.accent();
        float midY = TOP * 0.5f;
        float mark = 24f;
        float mx = narrow() ? (width - mark) * 0.5f : 14f;
        Shapes.shadow(ctx, mx, midY - mark * 0.5f + 2f, mark, mark, 8f, 8f, ColorUtil.withAlpha(accent, 0x50));
        Shapes.gradientV(ctx, mx, midY - mark * 0.5f, mark, mark, 8f,
                ColorUtil.lerp(accent, 0xFFFFFFFF, 0.2f), ColorUtil.lerp(accent, 0xFF000000, 0.35f));
        TextDraw.drawCentered(ctx, "VV", FontStyle.SMALL_MEDIUM, mx + mark * 0.5f,
                TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, midY), 0xFFFFFFFF);
        if (!narrow()) {
            TextDraw.draw(ctx, "Void Visuals", FontStyle.LABEL, mx + mark + 8f,
                    TextDraw.centerBaseline(FontStyle.LABEL, midY), Theme.TEXT);
        }

        Section[] sections = Section.values();
        float target = rowY(active.ordinal());
        if (!pillPlaced) {
            pillY.snap(target);
            pillPlaced = true;
        } else {
            pillY.animateTo(target);
        }
        float px = 7f;
        float pw = width - 14f;
        Shapes.rect(ctx, px, pillY.get(), pw, ROW, 8f, ColorUtil.withAlpha(accent, 0x2E));
        Shapes.outline(ctx, px, pillY.get(), pw, ROW, 8f, 1f, ColorUtil.withAlpha(accent, 0x40));
        Shapes.rect(ctx, px, pillY.get() + 7f, 2.5f, ROW - 14f, 1.25f, accent);

        for (int i = 0; i < sections.length; i++) {
            Section s = sections[i];
            float y = rowY(i);
            boolean over = contains(i, mouseX, mouseY);
            hover[i].animateTo(over ? 1f : 0f);
            float h = hover[i].get();
            if (h > 0.01f && s != active) {
                Shapes.rect(ctx, px, y, pw, ROW, 8f, ColorUtil.fade(0x0DFFFFFF, h));
            }
            boolean on = s == active;
            int color = on ? Theme.TEXT : ColorUtil.lerp(Theme.SUBTEXT, 0xFFDADAE0, h);
            float iconX = narrow() ? width * 0.5f : px + 15f;
            s.icon().paint(ctx, iconX, y + ROW * 0.5f, 11f, color);
            if (!narrow()) {
                TextDraw.draw(ctx, s.label(), FontStyle.SMALL_MEDIUM, px + 30f,
                        TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, y + ROW * 0.5f), color);
            } else if (over) {
                screen.tooltip(s.label());
            }
        }
    }

    private boolean contains(int i, float mouseX, float mouseY) {
        float y = rowY(i);
        return mouseX >= 7f && mouseX < width - 7f && mouseY >= y && mouseY < y + ROW;
    }

    /** @return the clicked section, or null. */
    Section clicked(float mouseX, float mouseY) {
        for (int i = 0; i < Section.values().length; i++) {
            if (contains(i, mouseX, mouseY)) {
                return Section.values()[i];
            }
        }
        return null;
    }
}
