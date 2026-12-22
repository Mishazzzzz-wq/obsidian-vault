package dev.voidvisuals.ui;

import dev.voidvisuals.config.UiSettings;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.page.ModuleSettingsPage;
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
 * toggles, right click opens its settings inside the panel), a tab bar at the top, and a theme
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
            new GradientTheme("Dune", UiSettings.DEFAULT_ACCENT, UiSettings.DEFAULT_ACCENT_END),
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

    private record PanelDef(String id, String title, List<Entry> entries) {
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
        // Fit the widest row of panels and the tallest collapsed panel (tabs above, margin below).
        int rowsMax = 0;
        for (PanelDef p : panels) {
            rowsMax = Math.max(rowsMax, p.entries().size());
        }
        float tallest = 62f + HEADER_H + rowsMax * ROW_H + 14f;
        ui = Math.min(1f, Math.min(this.width / total, this.height / Math.max(260f, tallest)));
        vw = this.width / ui;
        vh = this.height / ui;
    }

    public PanelScreen() {
        super(Text.literal(VoidVisuals.NAME + " " + VoidVisuals.VERSION));
        panels.add(category("visuals", "Visuals", Category.VISUALS));
        panels.add(category("pvp", "PvP", Category.PVP));
        panels.add(category("utility", "Utility", Category.UTILITY));
        List<Entry> client = new ArrayList<>();
        for (Section s : new Section[]{Section.COSMETICS, Section.CHARACTERS, Section.NAMESWITCH,
                Section.CONFIGS, Section.SETTINGS}) {
            client.add(new Entry(s.label(), "Opens " + s.label() + " in the full menu", null, s));
        }
        panels.add(new PanelDef("client", "Client", client));
    }

    private static PanelDef category(String id, String title, Category c) {
        List<Entry> list = new ArrayList<>();
        for (Module m : VoidVisuals.modules().inCategory(c)) {
            list.add(new Entry(m.name(), m.description(), m, null));
        }
        return new PanelDef(id, title, list);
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

    /**
     * One line in a panel: a module/link (0), one of an open module's settings (1), the "all settings" link (2)
     * or one of an open module's parts (3, the entry is the part).
     */
    private record Row(Entry entry, Setting<?> setting, int kind, float h) {
    }

    private static final java.util.Set<Module> EXPANDED = new java.util.HashSet<>();
    private static final float SET_H = 13f;
    private static final float NUM_H = 20f;

    private List<Row> rows(PanelDef p) {
        List<Row> out = new ArrayList<>();
        for (Entry e : p.entries()) {
            out.add(new Row(e, null, 0, ROW_H));
            if (e.module() != null && EXPANDED.contains(e.module())) {
                for (Module part : e.module().parts()) {
                    out.add(new Row(new Entry(part.name(), part.description(), part, null), null, 3, SET_H));
                }
                for (Setting<?> st : e.module().settings()) {
                    if (st.isVisible() && !st.isTransient()) {
                        out.add(new Row(e, st, 1, st instanceof NumberSetting ? NUM_H : SET_H));
                    }
                }
                out.add(new Row(e, null, 2, SET_H));
            }
        }
        return out;
    }

    private float contentHeight(PanelDef p) {
        float h = HEADER_H + 6f;
        for (Row r : rows(p)) {
            h += r.h();
        }
        return h;
    }

    private float panelHeight(PanelDef p, float y) {
        return Math.min(contentHeight(p), vh - y - 8f);
    }

    private float maxScroll(PanelDef p, float h) {
        return Math.max(0f, contentHeight(p) - h);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
        }
        ctx.fill(0, 0, width, height, ColorUtil.fade(0x66080602, open.get()));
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
        hits.clear();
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
        Shapes.rect(ctx, x0, y, total, h, 7f, 0xE614110B);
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

    private record Hit(float x, float y, float w, float h, Row row) {
    }

    private final List<Hit> hits = new ArrayList<>();
    private NumberSetting draggingNumber;
    private float numberBarX;
    private float numberBarW;
    private KeybindSetting listening;

    private static String numberText(NumberSetting n) {
        double v = n.get();
        if (v == 0 && n.zeroLabel() != null && !n.zeroLabel().isEmpty()) {
            return n.zeroLabel();
        }
        String t = n.step() >= 1 ? String.valueOf(Math.round(v)) : String.format("%.2f", v);
        return t + (n.suffix() == null ? "" : n.suffix());
    }

    private void renderPanel(DrawContext ctx, int index, PanelDef p, float mx, float my) {
        float[] pos = panelPos(index, p);
        float x = pos[0];
        float y = pos[1];
        float h = panelHeight(p, y);
        Shapes.shadow(ctx, x, y + 4f, PANEL_W, h, 9f, 14f, 0x70000000);
        Shapes.rect(ctx, x, y, PANEL_W, h, 9f, 0xF2120F09);
        Shapes.outline(ctx, x, y, PANEL_W, h, 9f, 0.75f, 0x12FFFFFF);
        TextDraw.draw(ctx, p.title(), FontStyle.SMALL_MEDIUM, x + 9f, y + 14f, Theme.TEXT);
        String tag = p.id().equals("client") ? VoidVisuals.VERSION : String.valueOf(p.entries().size());
        TextDraw.drawRight(ctx, tag, FontStyle.CAPTION, x + PANEL_W - 9f, y + 14f, Theme.SUBTEXT);
        float scroll = Math.min(scrolls.getOrDefault(p.id(), 0f), maxScroll(p, h));
        float clipTop = y + HEADER_H - 2f;
        float clipBottom = y + h - 3f;
        ctx.enableScissor((int) x, (int) clipTop, (int) (x + PANEL_W), (int) clipBottom);
        float ry = y + HEADER_H - scroll;
        int acc = accent();
        for (Row r : rows(p)) {
            boolean hover = mx >= x && mx < x + PANEL_W && my >= ry && my < ry + r.h() && my >= clipTop && my < clipBottom;
            if (ry + r.h() > clipTop && ry < clipBottom) {
                hits.add(new Hit(x, Math.max(ry, clipTop), PANEL_W, Math.min(ry + r.h(), clipBottom) - Math.max(ry, clipTop), r));
            }
            if (r.kind() == 0) {
                Entry e = r.entry();
                boolean on = e.module() != null && e.module().isEnabled();
                boolean open = e.module() != null && EXPANDED.contains(e.module());
                if (hover) {
                    Shapes.rect(ctx, x + 4f, ry, PANEL_W - 8f, r.h(), 4f, 0x10FFFFFF);
                    hoverText = e.description() + (e.module() != null ? "  ·  right click for settings" : "");
                }
                int col = hover || open ? acc : on ? Theme.TEXT : ColorUtil.fade(Theme.SUBTEXT, 0.95f);
                String mark = on ? "on" : e.section() != null ? ">" : "";
                float markW = mark.isEmpty() ? 0f : TextDraw.width(mark, FontStyle.CAPTION) + 6f;
                TextDraw.draw(ctx, TextDraw.ellipsize(e.name(), FontStyle.SMALL, PANEL_W - 18f - markW), FontStyle.SMALL,
                        x + 9f, ry + ROW_H * 0.5f + 3f, col);
                if (!mark.isEmpty()) {
                    TextDraw.drawRight(ctx, mark, FontStyle.CAPTION, x + PANEL_W - 9f, ry + ROW_H * 0.5f + 2.5f,
                            on ? acc : Theme.SUBTEXT);
                }
            } else if (r.kind() == 2) {
                TextDraw.draw(ctx, "All settings", FontStyle.CAPTION, x + 14f, ry + 8.5f, hover ? acc : Theme.SUBTEXT);
                TextDraw.drawRight(ctx, ">", FontStyle.CAPTION, x + PANEL_W - 9f, ry + 8.5f, hover ? acc : Theme.SUBTEXT);
            } else if (r.kind() == 3) {
                renderPart(ctx, r.entry(), x, ry, hover, acc);
            } else {
                renderSetting(ctx, r, x, ry, hover, acc);
            }
            if (r.kind() != 0) {
                Shapes.rect(ctx, x + 9f, ry, 1f, r.h(), 0f, ColorUtil.fade(acc, 0.45f));
            }
            ry += r.h();
        }
        ctx.disableScissor();
    }

    private void renderPart(DrawContext ctx, Entry e, float x, float ry, boolean hover, int acc) {
        if (hover) {
            Shapes.rect(ctx, x + 6f, ry, PANEL_W - 12f, SET_H, 3f, 0x0CFFFFFF);
            hoverText = e.description() + "  ·  right click for settings";
        }
        TextDraw.draw(ctx, TextDraw.ellipsize(e.name(), FontStyle.CAPTION, PANEL_W - 38f), FontStyle.CAPTION, x + 14f, ry + 8.5f,
                hover ? Theme.TEXT : 0xFFC6BB9F);
        checkbox(ctx, x + PANEL_W - 17f, ry + 2.5f, e.module().isSwitchedOn(), acc);
    }

    private static void checkbox(DrawContext ctx, float x, float y, boolean on, int acc) {
        if (on) {
            Shapes.rect(ctx, x, y, 8f, 8f, 2f, acc);
        } else {
            Shapes.outline(ctx, x, y, 8f, 8f, 2f, 0.8f, 0x55FFFFFF);
        }
    }

    private void renderSetting(DrawContext ctx, Row r, float x, float ry, boolean hover, int acc) {
        Setting<?> st = r.setting();
        if (hover) {
            Shapes.rect(ctx, x + 6f, ry, PANEL_W - 12f, r.h(), 3f, 0x0CFFFFFF);
            hoverText = st.description();
        }
        float lx = x + 14f;
        float right = x + PANEL_W - 9f;
        float base = ry + 8.5f;
        String name = st.name();
        int textCol = hover ? Theme.TEXT : 0xFFC6BB9F;
        if (st instanceof BooleanSetting b) {
            TextDraw.draw(ctx, TextDraw.ellipsize(name, FontStyle.CAPTION, PANEL_W - 38f), FontStyle.CAPTION, lx, base, textCol);
            checkbox(ctx, right - 8f, ry + 2.5f, b.get(), acc);
        } else if (st instanceof NumberSetting n) {
            String v = numberText(n);
            float vw2 = TextDraw.width(v, FontStyle.CAPTION);
            TextDraw.draw(ctx, TextDraw.ellipsize(name, FontStyle.CAPTION, PANEL_W - 30f - vw2), FontStyle.CAPTION, lx, base, textCol);
            TextDraw.drawRight(ctx, v, FontStyle.CAPTION, right, base, acc);
            float bw = right - lx;
            float f = Math.max(0f, Math.min(1f, n.fraction()));
            Shapes.rect(ctx, lx, ry + 13f, bw, 2.5f, 1.25f, 0x26FFFFFF);
            Shapes.gradientH(ctx, lx, ry + 13f, Math.max(2.5f, bw * f), 2.5f, 1.25f, acc, accentEnd());
            Shapes.circle(ctx, lx + bw * f, ry + 14.25f, 2.6f, Theme.TEXT);
        } else if (st instanceof ModeSetting m) {
            String v = m.get();
            float vw2 = Math.min(TextDraw.width(v, FontStyle.CAPTION), PANEL_W * 0.5f);
            TextDraw.draw(ctx, TextDraw.ellipsize(name, FontStyle.CAPTION, PANEL_W - 30f - vw2), FontStyle.CAPTION, lx, base, textCol);
            TextDraw.drawRight(ctx, TextDraw.ellipsize(v, FontStyle.CAPTION, PANEL_W * 0.5f), FontStyle.CAPTION, right, base, acc);
        } else if (st instanceof KeybindSetting k) {
            String v = listening == k ? "..." : dev.voidvisuals.ui.widget.KeybindButton.keyName(k.get());
            float kw = TextDraw.width(v, FontStyle.CAPTION) + 6f;
            TextDraw.draw(ctx, TextDraw.ellipsize(name, FontStyle.CAPTION, PANEL_W - 32f - kw), FontStyle.CAPTION, lx, base, textCol);
            Shapes.rect(ctx, right - kw, ry + 2f, kw, 9f, 2.5f, listening == k ? acc : 0xFF353025);
            TextDraw.draw(ctx, v, FontStyle.CAPTION, right - kw + 3f, base - 0.5f, Theme.TEXT);
        } else if (st instanceof ColorSetting c) {
            TextDraw.draw(ctx, TextDraw.ellipsize(name, FontStyle.CAPTION, PANEL_W - 38f), FontStyle.CAPTION, lx, base, textCol);
            Shapes.rect(ctx, right - 8f, ry + 2.5f, 8f, 8f, 2f, c.get() | 0xFF000000);
            Shapes.outline(ctx, right - 8f, ry + 2.5f, 8f, 8f, 2f, 0.7f, 0x55FFFFFF);
        } else {
            TextDraw.draw(ctx, TextDraw.ellipsize(name, FontStyle.CAPTION, PANEL_W - 38f), FontStyle.CAPTION, lx, base, textCol);
            TextDraw.drawRight(ctx, ">", FontStyle.CAPTION, right, base, Theme.SUBTEXT);
        }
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
        Shapes.rect(ctx, x, y, w, h, 12f, 0xF2120F09);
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
            if ((current | 0xFF000000) == t.from() && Theme.accentEnd() == t.to()) {
                Shapes.outline(ctx, cx, cy, cw, ch, 7f, 1.2f, 0xEEFFFFFF);
                TextDraw.drawRight(ctx, "Active", FontStyle.CAPTION, cx + cw - 8f, cy + 12f, Theme.TEXT);
            }
            TextDraw.draw(ctx, TextDraw.ellipsize(t.name(), FontStyle.SMALL_MEDIUM, cw - 50f), FontStyle.SMALL_MEDIUM, cx + 9f, cy + 12f, Theme.TEXT);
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
        listening = null;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (mx >= hit.x() && mx < hit.x() + hit.w() && my >= hit.y() && my < hit.y() + hit.h()) {
                clickRow(hit, (float) mx, click.button());
                return true;
            }
        }
        for (int i = panels.size() - 1; i >= 0; i--) {
            PanelDef p = panels.get(i);
            float[] pos = panelPos(i, p);
            if (mx >= pos[0] && mx < pos[0] + PANEL_W && my >= pos[1] && my < pos[1] + HEADER_H) {
                dragging = p.id();
                dragDX = (float) mx - pos[0];
                dragDY = (float) my - pos[1];
                return true;
            }
        }
        return true;
    }

    private void openFullSettings(Module module) {
        VVScreen s = new VVScreen();
        Category c = module.category();
        s.openSection(c == Category.PVP ? Section.PVP : c == Category.UTILITY ? Section.UTILITY : Section.VISUALS);
        client.setScreen(s);
        if (module.parent() != null) {
            // Back leads to the module it is part of.
            s.navigate(new ModuleSettingsPage(s, module.parent()));
        }
        s.navigate(new ModuleSettingsPage(s, module));
    }

    private void clickRow(Hit hit, float mx, int button) {
        Row r = hit.row();
        if (r.kind() == 0) {
            click(r.entry(), button);
            return;
        }
        Module module = r.entry().module();
        if (r.kind() == 2 || r.kind() == 3 && button == 1) {
            openFullSettings(module);
            return;
        }
        if (r.kind() == 3) {
            module.toggle();
            VoidVisuals.config().markDirty();
            return;
        }
        Setting<?> st = r.setting();
        if (st instanceof BooleanSetting b) {
            b.toggle();
        } else if (st instanceof NumberSetting n) {
            numberBarX = hit.x() + 14f;
            numberBarW = PANEL_W - 23f;
            draggingNumber = n;
            n.setFraction(Math.max(0f, Math.min(1f, (mx - numberBarX) / numberBarW)));
        } else if (st instanceof ModeSetting m) {
            m.cycle(button == 1 ? -1 : 1);
        } else if (st instanceof KeybindSetting k) {
            listening = k;
        } else {
            openFullSettings(module);
        }
        VoidVisuals.config().markDirty();
    }

    private void click(Entry e, int button) {
        if (e.section() != null) {
            VVScreen s = new VVScreen();
            s.openSection(e.section());
            client.setScreen(s);
            return;
        }
        if (button == 1) {
            if (!EXPANDED.remove(e.module())) {
                EXPANDED.add(e.module());
            }
            return;
        }
        if (button == 0) {
            e.module().toggle();
            VoidVisuals.config().markDirty();
        }
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (draggingNumber != null) {
            float f = (float) ((click.x() / ui - numberBarX) / numberBarW);
            draggingNumber.setFraction(Math.max(0f, Math.min(1f, f)));
            return true;
        }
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
        if (draggingNumber != null) {
            draggingNumber = null;
            VoidVisuals.config().markDirty();
        }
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
                float v = scrolls.getOrDefault(p.id(), 0f) - (float) verticalAmount * ROW_H * 1.5f;
                scrolls.put(p.id(), Math.max(0f, Math.min(v, maxScroll(p, h))));
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (listening != null) {
            listening.set(input.isEscape() || input.key() == GLFW.GLFW_KEY_BACKSPACE ? KeybindSetting.UNBOUND : input.key());
            listening = null;
            VoidVisuals.config().markDirty();
            return true;
        }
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
