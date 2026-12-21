package dev.voidvisuals.ui.page;

import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.SettingRow;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/**
 * A scrolling stack of {@link SettingRow}s inside a page's content area. Rows are re-stacked every
 * frame from their animated heights, so expanding a color picker or hiding a dependent setting
 * pushes the rows below it smoothly.
 */
final class SettingsList {
    private final List<SettingRow> rows;
    private final ScrollView scroll = new ScrollView();
    private String pendingFocus;
    private SettingRow flashRow;
    private long flashStart;

    SettingsList(List<SettingRow> rows) {
        this.rows = rows;
    }

    /** Scrolls to the row with this label on the next frame and briefly highlights it (global search). */
    void focus(String label) {
        pendingFocus = label;
    }

    ScrollView scroll() {
        return scroll;
    }

    void render(Page page, DrawContext ctx, float mouseX, float mouseY, float delta) {
        float stack = 0f;
        SettingRow lastShown = null;
        for (SettingRow row : rows) {
            float h = row.animatedHeight();
            row.setBounds(page.contentX, stack, page.contentWidth, h);
            row.setLast(false);
            stack += h;
            if (h > 0.01f) {
                lastShown = row;
            }
        }
        if (lastShown != null) {
            lastShown.setLast(true);
        }
        scroll.setSizes(stack + 6f, page.contentHeight);
        if (pendingFocus != null) {
            for (SettingRow row : rows) {
                if (row.isShown() && pendingFocus.equals(row.label())) {
                    scroll.reveal(Math.max(0f, row.y() - 30f), row.y() + row.height() + 30f);
                    flashRow = row;
                    flashStart = dev.voidvisuals.ui.anim.UiClock.nowMs();
                }
            }
            pendingFocus = null;
        }
        scroll.update();
        float offset = scroll.offset();
        boolean over = page.inContent(mouseX, mouseY);
        float localX = over ? mouseX : -10000f;
        float localY = over ? mouseY - page.contentY + offset : -10000f;

        page.enableContentScissor(ctx);
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(0f, page.contentY - offset);
        for (SettingRow row : rows) {
            float top = row.y() - offset;
            if (row.isShown() && top + row.height() >= -2f && top <= page.contentHeight + 2f) {
                if (row == flashRow) {
                    float age = (dev.voidvisuals.ui.anim.UiClock.nowMs() - flashStart) / 1400f;
                    if (age < 1f) {
                        float a = (float) Math.sin(Math.min(1f, age) * Math.PI);
                        dev.voidvisuals.render.gui.Shapes.rect(ctx, row.x() - 4f, row.y(), row.width() + 8f, row.height(), 8f,
                                dev.voidvisuals.util.ColorUtil.withAlpha(dev.voidvisuals.ui.Theme.accent(), (int) (0x40 * a)));
                    } else {
                        flashRow = null;
                    }
                }
                row.render(ctx, localX, localY, delta);
            }
        }
        m.popMatrix();
        ctx.disableScissor();
        scroll.renderBar(ctx, page.panelWidth - 6f, page.contentY, over);
    }

    private float toLocalY(Page page, float mouseY) {
        return mouseY - page.contentY + scroll.offset();
    }

    boolean mouseClicked(Page page, float mouseX, float mouseY, int button) {
        if (!page.inContent(mouseX, mouseY)) {
            return false;
        }
        float ly = toLocalY(page, mouseY);
        for (SettingRow row : rows) {
            if (row.isShown() && row.mouseClicked(mouseX, ly, button)) {
                return true;
            }
        }
        return false;
    }

    void mouseReleased(Page page, float mouseX, float mouseY, int button) {
        float ly = toLocalY(page, mouseY);
        for (SettingRow row : rows) {
            row.mouseReleased(mouseX, ly, button);
        }
    }

    void mouseDragged(Page page, float mouseX, float mouseY, int button) {
        float ly = toLocalY(page, mouseY);
        for (SettingRow row : rows) {
            row.mouseDragged(mouseX, ly, button);
        }
    }
}
