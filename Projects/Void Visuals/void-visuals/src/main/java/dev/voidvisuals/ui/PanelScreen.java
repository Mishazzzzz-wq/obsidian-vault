package dev.voidvisuals.ui;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.page.ModuleSettingsPage;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The "Panels" menu style: floating category panels with a check mark per module (left click
 * toggles, right click opens its settings in the full menu), a tab bar at the top, and a theme
 * grid of two-color gradients that sets the accent color. Panels can be dragged by their header.
 */
public final class PanelScreen extends Screen {
    private static final float PANEL_W = 112f;
    private static final float HEADER_H = 22f;
    private static final float ROW_H = 15f;
    private static final float GAP = 10f;
    private static final String[] TABS = {"Modules", "Themes", "Full Menu"};
    /** Dragged panel positions survive closing the menu (not saved to disk). */
    private static final Map<String, float[]> MOVED = new HashMap<>();
    private static int lastTab;

    /** A two-color theme: name, start, end. */
    public record GradientTheme(String name, int from, int to) {
    }

    public static final List<GradientTheme> THEMES = List.of(
            new GradientTheme("White - Silver", 0xFFFFFFFF, 0xFFA0A0A0),
            new GradientTheme("Green - Mint", 0xFF88FFB7, 0xFF5AF9C8),
            new GradientTheme("Mint - Cyan", 0xFF5AF9C8, 0xFF5AD8FF),
            new GradientTheme("Cyan - Blue", 0xFF5AD8FF, 0xFF6699FF),
            new GradientTheme("Blue - Purple", 0xFF6699FF, 0xFFB07CFF),
            new GradientTheme("Purple - Pink", 0xFFB07CFF, 0xFFFF7DC8),
            new GradientTheme("Pink - Red", 0xFFFF7DC8, 0xFFFF5A5A),
            new GradientTheme("Red - Orange", 0xFFFF5A5A, 0xFFFFA24A),
            new GradientTheme("Orange - Yellow", 0xFFFFA24A, 0xFFFFE45A),
            new GradientTheme("Yellow - Green", 0xFFFFE45A, 0xFF88FF6A),
            new GradientTheme("Neon Sunset", 0xFFFF3CAC, 0xFFFFB347),
            new GradientTheme("Cyberpunk", 0xFFFCEE0A, 0xFF00F0FF),
            new GradientTheme("Dracula", 0xFFBD93F9, 0xFFFF79C6),
            new GradientTheme("Nord", 0xFF88C0D0, 0xFF5E81AC),
            new GradientTheme("Vaporwave", 0xFFFF71CE, 0xFF01CDFE),
            new GradientTheme("Midnight", 0xFF6A5ACD, 0xFF1E1E5A),
            new GradientTheme("Void", 0xFF8B7CFF, 0xFF4FE3FF));

    private record Entry(String name, String description, Module module, Section section) {
    }

    private record PanelDef(String id, String title, Icons.Painter icon, List<Entry> entries) {
    }

    private final Animation open = new Animation(0f, 160f, Easing.EASE_OUT_CUBIC);
    private final List<PanelDef> panels = new ArrayList<>();
    private final Map<String, Float> scrolls = new HashMap<>();
    private int tab = lastTab;
    private boolean closing;
    private String hoverText;
    private String dragging;
    private float dragDX;
    private float dragDY;
    private float themesScroll;
    /** Menu scale so all panels fit; layout happens in virtual units vw x vh. */
    private float ui = 1f;
    private float vw;
    private float vh;

    private void computeScale() {
        float total = 4 * PANEL_W + 3 * GAP + 24f;
        ui = Math.min(1f, Math.min(this.width / total, this.height / 260f));
        vw = this.width / ui;
        vh = this.height / ui;
    }

    public PanelScreen() {
        super(Text.literal("Void Visuals"));
        panels.add(category("visuals", "Visuals", Icons::eye, Category.VISUALS));
        panels.add(category("pvp", "PvP", Icons::sword, Category.PVP));
        panels.add(category("utility", "Utility", Icons::crosshair, Category.UTILITY));
        List<Entry> client = new ArrayList<>();
        for (Section s : new Section[]{Section.COSMETICS, Section.CHARACTERS, Section.NAMESWITCH, Section.PACKS,
                Section.CONFIGS, Section.SETTINGS}) {
            client.add(new Entry(s.label(), "Opens " + s.label() + " in the full menu", null, s));
        }
        panels.add(new PanelDef("client", "Client", Icons::sparkle, client));
    }

    private static PanelDef category(String id, String title, Icons.Painter icon, Category c) {
        List<Entry> list = new ArrayList<>();
        for (Module m : VoidVisuals.modules().all()) {
            if (m.category() == c) {
                list.add(new Entry(m.name(), m.description(), m, null));
            }
        }
        return new PanelDef(id, title, icon, list);
    }

    @Override
    protected void init() {
        if (open.get() == 0f && !closing) {
            TextDraw.clearCache();
            open.animateTo(1f);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static int accent() {
        return Theme.accent();
    }

    private static int accentEnd() {
        return Theme.accentEnd();
    }

    // ------------------------------------------------------------------ layout

    private float[] panelPos(int index, PanelDef p) {
        float[] moved = MOVED.get(p.id());
        if (moved != null) {
            return moved;
        }
        float total = panels.size() * PANEL_W + (panels.size() - 1) * GAP;
        float x = (vw - total) * 0.5f + index * (PANEL_W + GAP);
        return new float[]{x, 62f};
    }

    private float panelHeight(PanelDef p, float y) {
        float full = HEADER_H + p.entries().size() * ROW_H + 6f;
        return Math.min(full, vh - y - 8f);
    }

    private float maxScroll(PanelDef p, float h) {
        return Math.max(0f, HEADER_H + p.entries().size() * ROW_H + 6f - h);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
        }
        ctx.fill(0, 0, width, height, ColorUtil.fade(0x66050507, open.get()));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        float p = open.get();
        if (closing && p <= 0.001f && !open.isRunning()) {
            client.send(() -> {
                if (client.currentScreen == this) {
                    super.close();
                }
            });
        }
        Shapes.resetAlpha();
        computeScale();
        TextDraw.setPixelScale((float) client.getWindow().getScaleFactor() * ui);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(ui, ui);
        Shapes.pushAlpha(p);
        hoverText = null;
        float mx = closing ? -1e4f : mouseX / ui;
        float my = closing ? -1e4f : mouseY / ui;
        renderTabs(ctx, mx, my);
        if (tab == 0) {
            for (int i = 0; i < panels.size(); i++) {
                renderPanel(ctx, i, panels.get(i), mx, my);
            }
        } else if (tab == 1) {
            renderThemes(ctx, mx, my);
        }
        if (hoverText != null) {
            TextDraw.drawCentered(ctx, hoverText, FontStyle.SMALL, vw * 0.5f, 52f, Theme.TEXT);
        }
        Shapes.popAlpha();
        ctx.getMatrices().popMatrix();
        TextDraw.setPixelScale((float) client.getWindow().getScaleFactor());
        dev.voidvisuals.hud.Notifications.render(ctx);
    }

    private float tabX(int i, float[] widths, float start) {
        float x = start;
        for (int k = 0; k < i; k++) {
            x += widths[k];
        }
        return x;
    }

    private float[] tabWidths() {
        float[] w = new float[TABS.length];
        for (int i = 0; i < TABS.length; i++) {
            w[i] = TextDraw.width(TABS[i], FontStyle.SMALL_MEDIUM) + 22f;
        }
        return w;
    }

    private void renderTabs(DrawContext ctx, float mx, float my) {
        float[] w = tabWidths();
        float total = 6f;
        for (float v : w) {
            total += v;
        }
        float x0 = (vw - total) * 0.5f;
        float y = 12f;
        float h = 20f;
        Shapes.shadow(ctx, x0, y, total, h, 7f, 8f, 0x55000000);
        Shapes.rect(ctx, x0, y, total, h, 7f, 0xE60E0E12);
        Shapes.outline(ctx, x0, y, total, h, 7f, 0.75f, 0x14FFFFFF);
        for (int i = 0; i < TABS.length; i++) {
            float tx = tabX(i, w, x0 + 3f);
            boolean hover = mx >= tx && mx < tx + w[i] && my >= y && my < y + h;
            if (i == tab) {
                Shapes.gradientH(ctx, tx, y + 3f, w[i], h - 6f, 5f, accent(), accentEnd());
            } else if (hover) {
                Shapes.rect(ctx, tx, y + 3f, w[i], h - 6f, 5f, 0x14FFFFFF);
            }
            int col = i == tab ? (ColorUtil.luminance(accent()) > 0.6f ? Theme.TEXT_DARK : Theme.TEXT)
                    : hover ? Theme.TEXT : Theme.SUBTEXT;
            TextDraw.drawCentered(ctx, TABS[i], FontStyle.SMALL_MEDIUM, tx + w[i] * 0.5f, y + h * 0.5f + 3f, col);
        }
    }

    private void renderPanel(DrawContext ctx, int index, PanelDef p, float mx, float my) {
        float[] pos = panelPos(index, p);
        float x = pos[0];
        float y = pos[1];
        float h = panelHeight(p, y);
        Shapes.shadow(ctx, x, y + 4f, PANEL_W, h, 9f, 14f, 0x70000000);
        Shapes.rect(ctx, x, y, PANEL_W, h, 9f, 0xF20C0C10);
        Shapes.outline(ctx, x, y, PANEL_W, h, 9f, 0.75f, 0x12FFFFFF);
        TextDraw.draw(ctx, p.title(), FontStyle.SMALL_MEDIUM, x + 9f, y + 14f, Theme.TEXT);
        p.icon().paint(ctx, x + PANEL_W - 13f, y + 11f, 9f, Theme.TEXT);
        float scroll = Math.min(scrolls.getOrDefault(p.id(), 0f), maxScroll(p, h));
        ctx.enableScissor((int) x, (int) (y + HEADER_H - 2f), (int) (x + PANEL_W), (int) (y + h - 3f));
        float ry = y + HEADER_H - scroll;
        for (Entry e : p.entries()) {
            boolean hover = mx >= x && mx < x + PANEL_W && my >= ry && my < ry + ROW_H
                    && my >= y + HEADER_H - 2f && my < y + h - 3f;
            boolean on = e.module() != null && e.module().isEnabled();
            if (hover) {
                Shapes.rect(ctx, x + 4f, ry, PANEL_W - 8f, ROW_H, 4f, 0x10FFFFFF);
                hoverText = e.description() + (e.module() != null ? "  ·  right click for settings" : "");
            }
            int col = hover ? accent() : on ? Theme.TEXT : ColorUtil.fade(Theme.SUBTEXT, 0.95f);
            TextDraw.draw(ctx, TextDraw.ellipsize(e.name(), FontStyle.SMALL, PANEL_W - 30f), FontStyle.SMALL,
                    x + 9f, ry + ROW_H * 0.5f + 3f, col);
            if (on) {
                Icons.check(ctx, x + PANEL_W - 13f, ry + ROW_H * 0.5f, 6f, 1.2f, Theme.TEXT);
            } else if (e.section() != null) {
                Icons.chevronRight(ctx, x + PANEL_W - 13f, ry + ROW_H * 0.5f, 5f, 1.1f, Theme.SUBTEXT);
            }
            ry += ROW_H;
        }
        ctx.disableScissor();
    }

    // ------------------------------------------------------------------ themes

    private float[] themesBox() {
        float w = Math.min(420f, vw - 40f);
        float h = Math.min(300f, vh - 70f);
        return new float[]{(vw - w) * 0.5f, 50f, w, h};
    }

    private void renderThemes(DrawContext ctx, float mx, float my) {
        float[] b = themesBox();
        float x = b[0];
        float y = b[1];
        float w = b[2];
        float h = b[3];
        Shapes.shadow(ctx, x, y + 4f, w, h, 12f, 16f, 0x70000000);
        Shapes.rect(ctx, x, y, w, h, 12f, 0xF20C0C10);
        Shapes.outline(ctx, x, y, w, h, 12f, 0.75f, 0x12FFFFFF);
        Shapes.gradientH(ctx, x + 10f, y + 10f, w - 20f, 18f, 6f, accent(), accentEnd());
        int onCol = ColorUtil.luminance(accent()) > 0.6f ? Theme.TEXT_DARK : Theme.TEXT;
        TextDraw.drawCentered(ctx, "Themes", FontStyle.SMALL_MEDIUM, x + w * 0.5f, y + 22f, onCol);
        float cw = (w - 30f) * 0.5f;
        float ch = 30f;
        float top = y + 36f;
        int rows = (THEMES.size() + 1) / 2;
        float max = Math.max(0f, rows * (ch + 6f) - (h - 44f));
        themesScroll = Math.max(0f, Math.min(themesScroll, max));
        ctx.enableScissor((int) x, (int) top, (int) (x + w), (int) (y + h - 6f));
        int current = VoidVisuals.config().ui().accentColor();
        for (int i = 0; i < THEMES.size(); i++) {
            GradientTheme t = THEMES.get(i);
            float cx = x + 10f + (i % 2) * (cw + 10f);
            float cy = top + (i / 2) * (ch + 6f) - themesScroll;
            boolean hover = mx >= cx && mx < cx + cw && my >= cy && my < cy + ch && my >= top && my < y + h - 6f;
            Shapes.gradientH(ctx, cx, cy, cw, ch, 7f, ColorUtil.fade(t.from(), 0.55f), ColorUtil.fade(t.to(), 0.55f));
            if (hover) {
                Shapes.rect(ctx, cx, cy, cw, ch, 7f, 0x18FFFFFF);
            }
            if ((current | 0xFF000000) == t.from() && VoidVisuals.config().ui().accentEnd == t.to()) {
                Shapes.outline(ctx, cx, cy, cw, ch, 7f, 1.2f, 0xEEFFFFFF);
                Icons.check(ctx, cx + cw - 12f, cy + ch * 0.5f, 7f, 1.4f, Theme.TEXT);
            }
            TextDraw.draw(ctx, t.name(), FontStyle.SMALL_MEDIUM, cx + 9f, cy + 12f, Theme.TEXT);
            TextDraw.draw(ctx, String.format("#%06X -> #%06X", t.from() & 0xFFFFFF, t.to() & 0xFFFFFF), FontStyle.CAPTION,
                    cx + 9f, cy + 23f, 0xCCFFFFFF);
        }
        ctx.disableScissor();
    }

    private GradientTheme themeAt(double mx, double my) {
        float[] b = themesBox();
        float cw = (b[2] - 30f) * 0.5f;
        float ch = 30f;
        float top = b[1] + 36f;
        if (my < top || my >= b[1] + b[3] - 6f) {
            return null;
        }
        for (int i = 0; i < THEMES.size(); i++) {
            float cx = b[0] + 10f + (i % 2) * (cw + 10f);
            float cy = top + (i / 2) * (ch + 6f) - themesScroll;
            if (mx >= cx && mx < cx + cw && my >= cy && my < cy + ch) {
                return THEMES.get(i);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) {
            return true;
        }
        computeScale();
        double mx = click.x() / ui;
        double my = click.y() / ui;
        float[] w = tabWidths();
        float total = 6f;
        for (float v : w) {
            total += v;
        }
        float x0 = (vw - total) * 0.5f;
        if (my >= 12f && my < 32f) {
            for (int i = 0; i < TABS.length; i++) {
                float tx = tabX(i, w, x0 + 3f);
                if (mx >= tx && mx < tx + w[i]) {
                    if (i == 2) {
                        client.setScreen(new VVScreen());
                    } else {
                        tab = i;
                        lastTab = i;
                    }
                    return true;
                }
            }
        }
        if (tab == 1) {
            GradientTheme t = themeAt(mx, my);
            if (t != null && click.button() == 0) {
                VoidVisuals.config().ui().accent.set(t.from());
                VoidVisuals.config().ui().accentEnd = t.to();
                VoidVisuals.config().markDirty();
            }
            return true;
        }
        for (int i = panels.size() - 1; i >= 0; i--) {
            PanelDef p = panels.get(i);
            float[] pos = panelPos(i, p);
            float h = panelHeight(p, pos[1]);
            if (mx < pos[0] || mx >= pos[0] + PANEL_W || my < pos[1] || my >= pos[1] + h) {
                continue;
            }
            if (my < pos[1] + HEADER_H) {
                dragging = p.id();
                dragDX = (float) mx - pos[0];
                dragDY = (float) my - pos[1];
                return true;
            }
            float scroll = Math.min(scrolls.getOrDefault(p.id(), 0f), maxScroll(p, h));
            int row = (int) Math.floor((my - pos[1] - HEADER_H + scroll) / ROW_H);
            if (row >= 0 && row < p.entries().size()) {
                click(p.entries().get(row), click.button());
            }
            return true;
        }
        return true;
    }

    private void click(Entry e, int button) {
        if (e.section() != null) {
            VVScreen s = new VVScreen();
            s.openSection(e.section());
            client.setScreen(s);
            return;
        }
        if (button == 1) {
            VVScreen s = new VVScreen();
            Category c = e.module().category();
            s.openSection(c == Category.PVP ? Section.PVP : c == Category.UTILITY ? Section.UTILITY : Section.VISUALS);
            client.setScreen(s);
            s.navigate(new ModuleSettingsPage(s, e.module()));
            return;
        }
        if (button == 0) {
            e.module().toggle();
            VoidVisuals.config().markDirty();
        }
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging != null) {
            float x = (float) (click.x() / ui) - dragDX;
            float y = (float) (click.y() / ui) - dragDY;
            x = Math.max(0f, Math.min(vw - PANEL_W, x));
            y = Math.max(36f, Math.min(vh - HEADER_H, y));
            MOVED.put(dragging, new float[]{x, y});
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double rawX, double rawY, double horizontalAmount, double verticalAmount) {
        double mouseX = rawX / ui;
        double mouseY = rawY / ui;
        if (tab == 1) {
            themesScroll -= (float) verticalAmount * 18f;
            return true;
        }
        for (int i = 0; i < panels.size(); i++) {
            PanelDef p = panels.get(i);
            float[] pos = panelPos(i, p);
            float h = panelHeight(p, pos[1]);
            if (mouseX >= pos[0] && mouseX < pos[0] + PANEL_W && mouseY >= pos[1] && mouseY < pos[1] + h) {
                float v = scrolls.getOrDefault(p.id(), 0f) - (float) verticalAmount * ROW_H;
                scrolls.put(p.id(), Math.max(0f, Math.min(v, maxScroll(p, h))));
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int menuKey = VoidVisuals.config().ui().menuKey.get();
        if (input.isEscape() || (menuKey != GLFW.GLFW_KEY_UNKNOWN && input.key() == menuKey)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        if (!closing) {
            closing = true;
            open.animateTo(0f);
        }
    }

    @Override
    public void removed() {
        VoidVisuals.config().markDirty();
    }
}
