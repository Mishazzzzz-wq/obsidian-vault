package dev.voidvisuals.ui.page;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.widget.Widget;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

/**
 * One screen of the menu. The base class draws the shared header: back chevron, title, subtitle
 * and an optional widget on the right (search pill or "Reset to default"). Subclasses fill the
 * content rectangle ({@link #contentX} etc.), which is laid out in panel-local units.
 */
public abstract class Page {
    public static final float PAD = 16f;
    public static final float HEADER_HEIGHT = 52f;
    private static final float BACK_HEIGHT = 22f;

    protected final VVScreen screen;
    /** Left edge of the page area (right of the sidebar). */
    protected float left;
    protected float panelWidth;
    protected float panelHeight;
    protected float contentX;
    protected float contentY;
    protected float contentWidth;
    protected float contentHeight;
    private final Animation backHover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);

    protected Page(VVScreen screen) {
        this.screen = screen;
    }

    public abstract String title();

    public abstract String subtitle();

    /** Whether the header shows the back chevron: only on sub-pages (root pages are picked in the sidebar). */
    public boolean hasBack() {
        return !root;
    }

    private boolean root;

    /** Root pages are opened from the sidebar and have no back chevron. */
    public final void markRoot() {
        root = true;
    }

    public final boolean isRoot() {
        return root;
    }

    /** Widget shown at the right of the header, or null. Its bounds are set by the header layout. */
    protected Widget headerWidget() {
        return null;
    }

    protected float headerWidgetWidth() {
        return 0f;
    }

    public void layout(float leftEdge, float panelW, float panelH) {
        this.left = leftEdge;
        this.panelWidth = panelW;
        this.panelHeight = panelH;
        this.contentX = leftEdge + PAD;
        this.contentY = HEADER_HEIGHT + 10f;
        this.contentWidth = panelW - leftEdge - PAD * 2f;
        this.contentHeight = panelH - contentY - 12f;
        Widget hw = headerWidget();
        if (hw != null) {
            float w = headerWidgetWidth();
            hw.setBounds(panelW - PAD - w, HEADER_HEIGHT * 0.5f - 12f, w, 24f);
        }
    }

    public final void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        renderHeader(ctx, mouseX, mouseY, delta);
        renderContent(ctx, mouseX, mouseY, delta);
    }

    private void renderHeader(DrawContext ctx, float mouseX, float mouseY, float delta) {
        float midY = HEADER_HEIGHT * 0.5f;
        float titleX = left + PAD;
        if (hasBack()) {
            backHover.animateTo(overBack(mouseX, mouseY) ? 1f : 0f);
            float h = backHover.get();
            float bw = backWidth();
            float by = midY - BACK_HEIGHT * 0.5f;
            Shapes.rect(ctx, left + PAD, by, bw, BACK_HEIGHT, Theme.PILL_RADIUS,
                    ColorUtil.lerp(Theme.CONTROL, Theme.CONTROL_HOVER, h));
            Shapes.outline(ctx, left + PAD, by, bw, BACK_HEIGHT, Theme.PILL_RADIUS, 1f, Theme.CONTROL_BORDER);
            TextDraw.drawCentered(ctx, "Back", FontStyle.SMALL_MEDIUM, left + PAD + bw * 0.5f,
                    TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, midY), ColorUtil.lerp(0xFFDDD2B8, Theme.TEXT, h));
            titleX = left + PAD + bw + 10f;
        }
        Widget hw = headerWidget();
        float titleRight = hw != null ? hw.x() - 12f : panelWidth - PAD;
        float titleBaseline = midY - 1.5f;
        TextDraw.draw(ctx, TextDraw.ellipsize(title(), FontStyle.TITLE, titleRight - titleX), FontStyle.TITLE,
                titleX, titleBaseline, Theme.TEXT);
        TextDraw.draw(ctx, TextDraw.ellipsize(subtitle(), FontStyle.SMALL, titleRight - titleX), FontStyle.SMALL,
                titleX, titleBaseline + 12.5f, Theme.SUBTEXT);
        if (hw != null) {
            hw.render(ctx, mouseX, mouseY, delta);
        }
        Shapes.rect(ctx, left, HEADER_HEIGHT, panelWidth - left, 1f, 0f, Theme.HAIRLINE);
    }

    private static float backWidth() {
        return (float) Math.ceil(TextDraw.width("Back", FontStyle.SMALL_MEDIUM) + 20f);
    }

    private boolean overBack(float mouseX, float mouseY) {
        float by = HEADER_HEIGHT * 0.5f - BACK_HEIGHT * 0.5f;
        return hasBack() && mouseX >= left + PAD - 2f && mouseX <= left + PAD + backWidth() + 2f
                && mouseY >= by - 2f && mouseY <= by + BACK_HEIGHT + 2f;
    }

    protected abstract void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta);

    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button == 0 && overBack(mouseX, mouseY)) {
            screen.back();
            return true;
        }
        Widget hw = headerWidget();
        if (hw != null && hw.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        return contentClicked(mouseX, mouseY, button);
    }

    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        return false;
    }

    public void mouseReleased(float mouseX, float mouseY, int button) {
        Widget hw = headerWidget();
        if (hw != null) {
            hw.mouseReleased(mouseX, mouseY, button);
        }
    }

    public void mouseDragged(float mouseX, float mouseY, int button) {
        Widget hw = headerWidget();
        if (hw != null) {
            hw.mouseDragged(mouseX, mouseY, button);
        }
    }

    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        return false;
    }

    /** Keys not consumed by a focused widget. */
    public boolean keyPressed(KeyInput input) {
        return false;
    }

    /** Typed characters while nothing is focused (list pages use this for type-to-search). */
    public boolean charTyped(CharInput input) {
        return false;
    }

    protected static boolean over(float x, float y, float w, float h, float mx, float my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    protected boolean inContent(float mouseX, float mouseY) {
        return mouseX >= contentX - 6f && mouseX < contentX + contentWidth + 6f
                && mouseY >= contentY && mouseY < contentY + contentHeight;
    }

    /** Clip rectangle for scrolled content; a little wider than the content so hover shadows show. */
    protected void enableContentScissor(DrawContext ctx) {
        ctx.enableScissor((int) (contentX - 8f), (int) contentY, (int) Math.ceil(contentX + contentWidth + 8f),
                (int) Math.ceil(contentY + contentHeight));
    }
}
