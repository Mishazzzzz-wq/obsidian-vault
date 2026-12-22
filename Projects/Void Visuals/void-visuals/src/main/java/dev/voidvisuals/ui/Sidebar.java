package dev.voidvisuals.ui;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

/**
 * Left navigation column: name and version as text, one text row per {@link Section}, and an active
 * pill that slides between rows. The column is as wide as its longest label, so nothing clips at any
 * GUI scale; narrow panels use a tighter padding and the smaller font.
 */
public final class Sidebar {
    private static final float MAX_ROW = 26f;
    private static final float TOP = 52f;
    private static final float PX = 7f;

    private final VVScreen screen;
    private final Animation pillY = new Animation(0f, 220f, Easing.EASE_OUT_CUBIC);
    private final Animation[] hover = new Animation[Section.values().length];
    private boolean pillPlaced;
    private float width = 128f;
    private float row = MAX_ROW;
    private boolean compact;

    Sidebar(VVScreen screen) {
        this.screen = screen;
        for (int i = 0; i < hover.length; i++) {
            hover[i] = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
        }
    }

    public float width() {
        return width;
    }

    private FontStyle rowFont() {
        return compact ? FontStyle.SMALL : FontStyle.SMALL_MEDIUM;
    }

    private float textInset() {
        return compact ? 9f : 14f;
    }

    void layout(float panelWidth, float panelHeight) {
        compact = panelWidth < 560f;
        float widest = TextDraw.width(dev.voidvisuals.VoidVisuals.NAME, compact ? FontStyle.SMALL_MEDIUM : FontStyle.LABEL);
        for (Section s : Section.values()) {
            widest = Math.max(widest, TextDraw.width(s.label(), rowFont()));
        }
        width = (float) Math.ceil(widest + PX * 2f + textInset() * 2f);
        // Shrink rows so every section fits, however short the panel is.
        int n = Section.values().length;
        row = Math.max(16f, Math.min(MAX_ROW, (panelHeight - TOP - 14f) / n - 3f));
    }

    private float rowY(int i) {
        return TOP + 6f + i * (row + 3f);
    }

    void render(DrawContext ctx, float panelWidth, float panelHeight, Section active, float mouseX, float mouseY) {
        // Slightly darker column with a hairline divider.
        Shapes.slice(ctx, 0f, 0f, panelWidth, panelHeight, Theme.PANEL_RADIUS, 0f, width, 0x40000000, 0x40000000);
        Shapes.rect(ctx, width - 1f, 10f, 1f, panelHeight - 20f, 0f, Theme.HAIRLINE);

        int accent = Theme.accent();
        float tx = PX + textInset();
        FontStyle nameFont = compact ? FontStyle.SMALL_MEDIUM : FontStyle.LABEL;
        TextDraw.draw(ctx, dev.voidvisuals.VoidVisuals.NAME, nameFont, tx, TOP * 0.5f - 1f, Theme.TEXT);
        TextDraw.draw(ctx, dev.voidvisuals.VoidVisuals.VERSION, FontStyle.CAPTION, tx, TOP * 0.5f + 10f, accent);

        Section[] sections = Section.values();
        float target = rowY(active.ordinal());
        if (!pillPlaced) {
            pillY.snap(target);
            pillPlaced = true;
        } else {
            pillY.animateTo(target);
        }
        float pw = width - PX * 2f;
        Shapes.rect(ctx, PX, pillY.get(), pw, row, 8f, ColorUtil.withAlpha(accent, 0x2E));
        Shapes.outline(ctx, PX, pillY.get(), pw, row, 8f, 1f, ColorUtil.withAlpha(accent, 0x40));
        Shapes.rect(ctx, PX, pillY.get() + 7f, 2.5f, row - 14f, 1.25f, accent);

        FontStyle font = rowFont();
        for (int i = 0; i < sections.length; i++) {
            Section s = sections[i];
            float y = rowY(i);
            boolean over = contains(i, mouseX, mouseY);
            hover[i].animateTo(over ? 1f : 0f);
            float h = hover[i].get();
            if (h > 0.01f && s != active) {
                Shapes.rect(ctx, PX, y, pw, row, 8f, ColorUtil.fade(0x0DFFFFFF, h));
            }
            boolean on = s == active;
            int color = on ? Theme.TEXT : ColorUtil.lerp(Theme.SUBTEXT, 0xFFE6DCC2, h);
            TextDraw.draw(ctx, s.label(), font, tx, TextDraw.centerBaseline(font, y + row * 0.5f), color);
        }
    }

    private boolean contains(int i, float mouseX, float mouseY) {
        float y = rowY(i);
        return mouseX >= PX && mouseX < width - PX && mouseY >= y && mouseY < y + row;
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
