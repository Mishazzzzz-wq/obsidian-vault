package dev.voidvisuals.ui;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.UiSettings;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.ui.page.Page;
import dev.voidvisuals.ui.widget.UiHost;
import dev.voidvisuals.ui.widget.Widget;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The Dune Client menu. The world behind it blurs in while the panel fades and scales from 95% to
 * 100% (~180 ms, ease-out); closing plays the same animation backwards. Pages slide and cross-fade
 * when navigating. All drawing happens in panel-local units: (0, 0) is the panel's top-left corner.
 */
public final class VVScreen extends Screen implements UiHost {
    private static final float OPEN_MS = 180f;
    private static final float PAGE_MS = 230f;
    private static final float SLIDE = 26f;

    private final Animation open = new Animation(0f, OPEN_MS, Easing.EASE_OUT_CUBIC);
    private final Animation transition = new Animation(1f, PAGE_MS, Easing.EASE_OUT_CUBIC);
    private final Animation toastAnim = new Animation(0f, 200f, Easing.EASE_OUT_CUBIC);
    private final Deque<Page> history = new ArrayDeque<>();
    private Page page;
    private Page previous;
    private int direction = 1;
    private Widget focused;
    private boolean closing;
    private boolean closeQueued;
    private boolean started;
    private boolean mouseDown;
    private float appliedGuiScale = -1f;
    private float uiScale = 1f;
    private float panelWidth;
    private float panelHeight;
    private String toastText = "";
    private boolean toastError;
    private long toastUntil;
    private final Sidebar sidebar = new Sidebar(this);
    private Section section;
    private String tooltip;
    private String shownTooltip = "";
    private long tooltipSince;
    private float lastMouseX;
    private float lastMouseY;

    public VVScreen() {
        super(Text.literal(VoidVisuals.NAME + " " + dev.voidvisuals.VoidVisuals.VERSION));
        this.section = Section.byName(VoidVisuals.config().ui().lastSection);
        this.page = section.create(this);
        this.page.markRoot();
        VoidVisuals.config().onSaved(() -> {
            if (net.minecraft.client.MinecraftClient.getInstance().currentScreen == this && !closing) {
                toast("Config saved", false);
            }
        });
    }

    public Page currentPage() {
        return page;
    }

    public Section section() {
        return section;
    }

    /** Shows a tooltip near the mouse this frame (after a short hover delay). Call during render. */
    public void tooltip(String text) {
        this.tooltip = text;
    }

    /** Switches to a sidebar section: clears the back history and opens its root page. */
    public void openSection(Section next) {
        if (next == section && history.isEmpty()) {
            return;
        }
        clearFocus();
        direction = next.ordinal() >= section.ordinal() ? 1 : -1;
        history.clear();
        previous = page;
        section = next;
        page = next.create(this);
        page.markRoot();
        transition.snap(0f);
        transition.animateTo(1f);
        VoidVisuals.config().ui().lastSection = next.name();
        VoidVisuals.config().markDirty();
    }

    /** Blur radius the menu wants right now, or -1 when this menu isn't open. Read by a mixin. */
    public static int menuBlurRadius() {
        if (net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof VVScreen screen) {
            float strength = VoidVisuals.config().ui().blurStrength.get().floatValue();
            return Math.round(strength * 10f * screen.open.get());
        }
        return -1;
    }

    @Override
    protected void init() {
        if (!started) {
            // Fonts may have changed with a resource reload since the menu was last open.
            dev.voidvisuals.render.gui.TextDraw.clearCache();
            started = true;
            open.snap(0f);
            open.animateTo(1f);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ------------------------------------------------------------------ layout

    private void computeLayout() {
        UiSettings ui = VoidVisuals.config().ui();
        if (!mouseDown || appliedGuiScale < 0f) {
            appliedGuiScale = ui.guiScale.get().floatValue();
        }
        float mcScale = (float) client.getWindow().getScaleFactor();
        uiScale = appliedGuiScale > 0f ? appliedGuiScale / mcScale : 1f;
        float sw = width / uiScale;
        float sh = height / uiScale;
        panelWidth = clamp(sw * 0.68f, Math.min(480f, sw * 0.96f), 800f);
        panelHeight = clamp(sh * 0.70f, Math.min(300f, sh * 0.94f), 500f);
        sidebar.layout(panelWidth, panelHeight);
        TextDraw.setPixelScale(mcScale * uiScale);
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    private float scale() {
        return uiScale * (0.95f + 0.05f * open.get());
    }

    private float toLocalX(double mouseX) {
        return (float) ((mouseX - width * 0.5) / scale() + panelWidth * 0.5);
    }

    private float toLocalY(double mouseY) {
        return (float) ((mouseY - height * 0.5) / scale() + panelHeight * 0.5);
    }

    // ------------------------------------------------------------------ rendering

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
        }
        if (menuBlurRadius() >= 1) {
            ctx.applyBlur();
        }
        float p = open.get();
        ctx.fill(0, 0, width, height, ColorUtil.fade(0x5A080602, p));
    }

    private static final int PERF_ID = dev.voidvisuals.perf.Perf.id("Menu UI");

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long perfStart = dev.voidvisuals.perf.Perf.start();
        try {
            renderImpl(ctx, mouseX, mouseY, delta);
        } finally {
            dev.voidvisuals.perf.Perf.end(PERF_ID, perfStart);
        }
    }

    private void renderImpl(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Shapes.resetAlpha();
        computeLayout();
        float p = open.get();
        if (closing && p <= 0.001f && !open.isRunning() && !closeQueued) {
            closeQueued = true;
            client.send(this::finishClose);
        }
        float s = scale();
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(width * 0.5f, height * 0.5f);
        m.scale(s, s);
        m.translate(-panelWidth * 0.5f, -panelHeight * 0.5f);
        Shapes.pushAlpha(p);

        Shapes.shadow(ctx, 6f, 14f, panelWidth - 12f, panelHeight - 8f, Theme.PANEL_RADIUS, 26f, Theme.PANEL_SHADOW);
        Shapes.rect(ctx, 0f, 0f, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);
        renderTopGlow(ctx);
        Shapes.outline(ctx, 0f, 0f, panelWidth, panelHeight, Theme.PANEL_RADIUS, 1f, Theme.PANEL_BORDER);

        float lx = closing ? -10000f : toLocalX(mouseX);
        float ly = closing ? -10000f : toLocalY(mouseY);
        lastMouseX = lx;
        lastMouseY = ly;
        tooltip = null;
        sidebar.render(ctx, panelWidth, panelHeight, section, lx, ly);
        float left = sidebar.width();
        page.layout(left, panelWidth, panelHeight);
        ctx.enableScissor((int) left, 0, (int) Math.ceil(panelWidth), (int) Math.ceil(panelHeight));
        float t = transition.get();
        if (previous != null && t < 1f) {
            previous.layout(left, panelWidth, panelHeight);
            Shapes.pushAlpha(1f - t);
            m.pushMatrix();
            m.translate(-SLIDE * t * direction, 0f);
            previous.render(ctx, -10000f, -10000f, delta);
            m.popMatrix();
            Shapes.popAlpha();
            float in = SLIDE * (1f - t) * direction;
            Shapes.pushAlpha(t);
            m.pushMatrix();
            m.translate(in, 0f);
            page.render(ctx, lx - in, ly, delta);
            m.popMatrix();
            Shapes.popAlpha();
        } else {
            previous = null;
            page.render(ctx, lx, ly, delta);
        }
        ctx.disableScissor();
        renderToast(ctx);
        renderTooltip(ctx);

        Shapes.popAlpha();
        m.popMatrix();
        // Module notifications (e.g. a preset was applied) stay sharp above the blurred world.
        dev.voidvisuals.hud.Notifications.render(ctx);
    }

    /** A soft accent glow that drifts slowly along the panel's top edge. */
    private void renderTopGlow(DrawContext ctx) {
        int accent = Theme.accent();
        float t = UiClock.nowSeconds();
        float span = panelWidth * 0.42f;
        float cx = panelWidth * 0.5f + (float) Math.sin(t * 0.6f) * panelWidth * 0.22f;
        float x0 = Math.max(Theme.PANEL_RADIUS, cx - span * 0.5f);
        float x1 = Math.min(panelWidth - Theme.PANEL_RADIUS, cx + span * 0.5f);
        int clear = ColorUtil.withAlpha(accent, 0);
        Shapes.shadow(ctx, x0 + 10f, -1f, Math.max(1f, x1 - x0 - 20f), 2f, 1f, 14f, ColorUtil.withAlpha(accent, 0x38));
        float mid = (x0 + x1) * 0.5f;
        Shapes.gradientH(ctx, x0, 0f, mid - x0, 1f, 0f, clear, ColorUtil.withAlpha(accent, 0xCC));
        Shapes.gradientH(ctx, mid, 0f, x1 - mid, 1f, 0f, ColorUtil.withAlpha(accent, 0xCC), clear);
    }

    private void renderTooltip(DrawContext ctx) {
        if (tooltip == null || tooltip.isEmpty()) {
            shownTooltip = "";
            return;
        }
        long now = UiClock.nowMs();
        if (!tooltip.equals(shownTooltip)) {
            shownTooltip = tooltip;
            tooltipSince = now;
        }
        float a = Math.min(1f, Math.max(0f, (now - tooltipSince - 350f) / 120f));
        if (a <= 0f) {
            return;
        }
        FontStyle font = FontStyle.SMALL;
        float w = TextDraw.width(tooltip, font) + 14f;
        float h = 17f;
        float x = Math.min(lastMouseX + 10f, panelWidth - w - 4f);
        float y = Math.min(lastMouseY + 12f, panelHeight - h - 4f);
        Shapes.pushAlpha(a);
        Shapes.shadow(ctx, x, y + 2f, w, h, 6f, 6f, 0x80000000);
        Shapes.rect(ctx, x, y, w, h, 6f, 0xFF302A1D);
        Shapes.outline(ctx, x, y, w, h, 6f, 1f, 0x1AFFFFFF);
        TextDraw.draw(ctx, tooltip, font, x + 7f, TextDraw.centerBaseline(font, y + h * 0.5f), Theme.TEXT);
        Shapes.popAlpha();
    }

    private void renderToast(DrawContext ctx) {
        toastAnim.animateTo(UiClock.nowMs() < toastUntil ? 1f : 0f);
        float a = toastAnim.get();
        if (a <= 0.01f || toastText.isEmpty()) {
            return;
        }
        FontStyle font = FontStyle.SMALL_MEDIUM;
        float w = TextDraw.width(toastText, font) + 28f;
        float h = 22f;
        float x = sidebar.width() + (panelWidth - sidebar.width() - w) * 0.5f;
        float y = panelHeight - h - 12f + (1f - a) * 8f;
        Shapes.pushAlpha(a);
        Shapes.shadow(ctx, x, y + 3f, w, h, 11f, 8f, 0x80000000);
        Shapes.rect(ctx, x, y, w, h, 11f, 0xFF2A2519);
        Shapes.outline(ctx, x, y, w, h, 11f, 1f, 0x1AFFFFFF);
        int dot = toastError ? Theme.DANGER : Theme.SUCCESS;
        Shapes.circle(ctx, x + 11f, y + h * 0.5f, 2.5f, dot);
        TextDraw.draw(ctx, toastText, font, x + 18f, TextDraw.centerBaseline(font, y + h * 0.5f), Theme.TEXT);
        Shapes.popAlpha();
    }

    // ------------------------------------------------------------------ navigation

    public void navigate(Page next) {
        clearFocus();
        history.push(page);
        previous = page;
        page = next;
        direction = 1;
        transition.snap(0f);
        transition.animateTo(1f);
    }

    public void back() {
        if (history.isEmpty()) {
            close();
            return;
        }
        clearFocus();
        previous = page;
        page = history.pop();
        direction = -1;
        transition.snap(0f);
        transition.animateTo(1f);
    }

    @Override
    public void close() {
        if (!closing) {
            closing = true;
            clearFocus();
            open.animateTo(0f);
        }
    }

    private void finishClose() {
        if (client.currentScreen == this) {
            super.close();
        }
    }

    @Override
    public void removed() {
        clearFocus();
        VoidVisuals.config().markDirty();
    }

    // ------------------------------------------------------------------ UiHost

    @Override
    public void requestFocus(Widget widget) {
        if (focused != widget) {
            clearFocus();
            focused = widget;
        }
    }

    @Override
    public void releaseFocus(Widget widget) {
        if (focused == widget) {
            focused = null;
            widget.onFocusLost();
        }
    }

    @Override
    public boolean isFocused(Widget widget) {
        return focused == widget;
    }

    private void clearFocus() {
        if (focused != null) {
            Widget old = focused;
            focused = null;
            old.onFocusLost();
        }
    }

    @Override
    public void toast(String message, boolean error) {
        toastText = message;
        toastError = error;
        toastUntil = UiClock.nowMs() + 2200L;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) {
            return true;
        }
        mouseDown = true;
        // Any click ends text entry / key listening; the clicked widget takes focus again if needed.
        clearFocus();
        float lx = toLocalX(click.x());
        float ly = toLocalY(click.y());
        if (lx < sidebar.width()) {
            Section hit = click.button() == 0 ? sidebar.clicked(lx, ly) : null;
            if (hit != null) {
                openSection(hit);
            }
            return true;
        }
        page.mouseClicked(lx, ly, click.button());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        mouseDown = false;
        if (!closing) {
            page.mouseReleased(toLocalX(click.x()), toLocalY(click.y()), click.button());
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (!closing) {
            page.mouseDragged(toLocalX(click.x()), toLocalY(click.y()), click.button());
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (!closing) {
            page.mouseScrolled(toLocalX(mouseX), toLocalY(mouseY), verticalAmount);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (closing) {
            return true;
        }
        if (page instanceof dev.voidvisuals.ui.page.SearchPage search && search.navigationKey(input)) {
            return true;
        }
        if (focused != null && focused.keyPressed(input)) {
            return true;
        }
        if (input.isEscape()) {
            back();
            return true;
        }
        if (focused == null && input.key() == GLFW.GLFW_KEY_F && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
            if (!(page instanceof dev.voidvisuals.ui.page.SearchPage)) {
                navigate(new dev.voidvisuals.ui.page.SearchPage(this));
            }
            return true;
        }
        int menuKey = VoidVisuals.config().ui().menuKey.get();
        if (focused == null && menuKey != GLFW.GLFW_KEY_UNKNOWN && input.key() == menuKey) {
            close();
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_BACKSPACE && focused == null && !history.isEmpty()) {
            back();
            return true;
        }
        return page.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (closing) {
            return true;
        }
        if (focused != null) {
            return focused.charTyped(input);
        }
        return page.charTyped(input);
    }
}
