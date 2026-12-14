package dev.voidvisuals.ui.page;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.packs.PackDef;
import dev.voidvisuals.packs.Packs;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.ToggleSwitch;
import dev.voidvisuals.util.ColorUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

/**
 * Packs: the built-in generated packs (themes, weapon colors, SpearMace) and any zip from
 * config/voidvisuals/packs/. Toggle to enable (they stack), arrows to reorder (top wins), the gear
 * for the tinter and pack options. The PvP Preset row applies the PvP module tweaks in one click.
 */
public final class PacksPage extends Page {
    private static final float ROW_H = 44f;
    private static final float GAP = 5f;
    private static final float THUMB = 32f;

    private final ScrollView scroll = new ScrollView();
    private final Map<String, Animation> hover = new HashMap<>();
    private final Map<String, ToggleSwitch> toggles = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private final PillButton folder;
    private final PillButton reload;
    private final ToggleSwitch presetToggle;
    private float listTop;
    private float listBottom;

    private record Hit(float x, float y, float w, float h, Runnable action) {
        boolean contains(float mx, float my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public PacksPage(VVScreen screen) {
        super(screen);
        this.folder = new PillButton("Open folder", PillButton.Kind.NEUTRAL, () -> Packs.get().openFolder());
        this.reload = new PillButton("Reload", PillButton.Kind.NEUTRAL, () -> {
            Packs.get().rescan();
            screen.toast("Packs folder rescanned", false);
        }).icon((ctx, cx, cy, color) -> Icons.reset(ctx, cx, cy, 9f, color));
        this.presetToggle = new ToggleSwitch(() -> Modules.PVP_PRESET.isEnabled(), on -> Modules.PVP_PRESET.setEnabled(on));
    }

    @Override
    public String title() {
        return "Packs";
    }

    @Override
    public String subtitle() {
        long on = Packs.get().list().stream().filter(e -> Packs.get().enabled(e)).count();
        return on == 0 ? "Generated and imported packs · they stack, top wins" : on + " enabled · they stack, top wins";
    }

    private Animation anim(String key) {
        return hover.computeIfAbsent(key, k -> new Animation(0f, 130f, Easing.EASE_OUT_QUAD));
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        hits.clear();
        Packs packs = Packs.get();
        float x = contentX;
        float w = contentWidth;
        float y = contentY;

        float fw = folder.preferredWidth() + 6f;
        float lw = reload.preferredWidth() + 8f;
        folder.setBounds(x + w - fw, y, fw, PillButton.HEIGHT);
        reload.setBounds(x + w - fw - 6f - lw, y, lw, PillButton.HEIGHT);
        folder.render(ctx, mouseX, mouseY, delta);
        reload.render(ctx, mouseX, mouseY, delta);
        String status = packs.status();
        TextDraw.draw(ctx, TextDraw.ellipsize("Import: drop resource pack .zip files into the folder"
                        + (status.isEmpty() ? "" : " · " + status), FontStyle.SMALL, w - fw - lw - 18f),
                FontStyle.SMALL, x, TextDraw.centerBaseline(FontStyle.SMALL, y + PillButton.HEIGHT * 0.5f), Theme.SUBTEXT);
        y += PillButton.HEIGHT + 8f;

        listTop = y;
        listBottom = contentY + contentHeight;
        List<Packs.Entry> list = packs.list();
        int rows = list.size() + 1;
        scroll.setSizes(rows * (ROW_H + GAP), listBottom - listTop);
        scroll.update();
        float off = scroll.offset();
        ctx.enableScissor((int) (x - 4f), (int) listTop, (int) Math.ceil(x + w + 4f), (int) Math.ceil(listBottom));
        float ry = listTop - off;
        renderPresetRow(ctx, x, ry, w, mouseX, mouseY, delta);
        ry += ROW_H + GAP;
        for (int i = 0; i < list.size(); i++) {
            if (ry + ROW_H >= listTop && ry <= listBottom) {
                renderRow(ctx, list.get(i), i, list.size(), x, ry, w, mouseX, mouseY, delta);
            }
            ry += ROW_H + GAP;
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, listTop, over(x, listTop, w, listBottom - listTop, mouseX, mouseY));
    }

    private float card(DrawContext ctx, String key, boolean on, float x, float y, float w, float mouseX, float mouseY) {
        boolean ho = mouseY >= listTop && mouseY < listBottom && over(x, y, w, ROW_H, mouseX, mouseY);
        Animation h = anim("row" + key);
        h.animateTo(ho ? 1f : 0f);
        Animation onA = anim("on" + key);
        onA.animateTo(on ? 1f : 0f);
        float hv = h.get();
        int offC = ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, hv);
        int onC = ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, hv);
        Shapes.rect(ctx, x, y, w, ROW_H, Theme.CARD_RADIUS, ColorUtil.lerp(offC, onC, onA.get()));
        Shapes.outline(ctx, x, y, w, ROW_H, Theme.CARD_RADIUS, 1f,
                ColorUtil.lerp(0x0DFFFFFF, ColorUtil.fade(Theme.accent(), 0.55f), onA.get()));
        return hv;
    }

    private void renderPresetRow(DrawContext ctx, float x, float y, float w, float mouseX, float mouseY, float delta) {
        boolean on = Modules.PVP_PRESET.isEnabled();
        card(ctx, "preset", on, x, y, w, mouseX, mouseY);
        float bx = x + 6f;
        float by = y + (ROW_H - THUMB) * 0.5f;
        Shapes.rect(ctx, bx, by, THUMB, THUMB, 6f, 0x30000000);
        Icons.sword(ctx, bx + THUMB * 0.5f, by + THUMB * 0.5f, 15f, on ? Theme.accent() : Theme.SUBTEXT);
        float tx = bx + THUMB + 8f;
        float right = x + w - 8f - ToggleSwitch.WIDTH - 30f;
        float base = y + ROW_H * 0.5f - 2f;
        TextDraw.draw(ctx, "PvP Preset", FontStyle.SMALL_MEDIUM, tx, base, Theme.TEXT);
        TextDraw.draw(ctx, TextDraw.ellipsize("Low fire, low shield, clean hits, small totem, crosshair · off undoes it",
                FontStyle.SMALL, right - tx), FontStyle.SMALL, tx, base + 12f, Theme.SUBTEXT);
        presetToggle.setBounds(x + w - 8f - ToggleSwitch.WIDTH, y + (ROW_H - ToggleSwitch.HEIGHT) * 0.5f,
                ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
        presetToggle.render(ctx, mouseX, mouseY, delta);
        gear(ctx, x + w - 8f - ToggleSwitch.WIDTH - 16f, y + ROW_H * 0.5f, mouseX, mouseY, "Preset settings",
                () -> screen.navigate(new ModuleSettingsPage(screen, Modules.PVP_PRESET)));
        hits.add(new Hit(x, y, w, ROW_H, () -> Modules.PVP_PRESET.setEnabled(!on)));
    }

    private void renderRow(DrawContext ctx, Packs.Entry e, int index, int count, float x, float y, float w,
                           float mouseX, float mouseY, float delta) {
        Packs packs = Packs.get();
        boolean on = packs.enabled(e);
        card(ctx, e.id, on, x, y, w, mouseX, mouseY);

        float bx = x + 6f;
        float by = y + (ROW_H - THUMB) * 0.5f;
        drawThumb(ctx, e, bx, by);

        float controls = ToggleSwitch.WIDTH + 30f + 40f;
        float tx = bx + THUMB + 8f;
        float tw = x + w - 8f - controls - tx;
        String tag = e.builtin() ? kindLabel(e.def) : "Imported";
        float base = y + ROW_H * 0.5f - 2f;
        String name = TextDraw.ellipsize(e.name, FontStyle.SMALL_MEDIUM, tw - TextDraw.width(tag, FontStyle.SMALL) - 12f);
        TextDraw.draw(ctx, name, FontStyle.SMALL_MEDIUM, tx, base, Theme.TEXT);
        float tagX = tx + TextDraw.width(name, FontStyle.SMALL_MEDIUM) + 6f;
        TextDraw.draw(ctx, tag, FontStyle.SMALL, tagX, base, ColorUtil.fade(Theme.SUBTEXT, 0.8f));
        String desc = e.description.isEmpty() ? (e.builtin() ? "" : "Resource pack") : e.description;
        if (!packs.settings(e).tint.isIdentity()) {
            desc = "Tinted · " + desc;
        }
        TextDraw.draw(ctx, TextDraw.ellipsize(desc, FontStyle.SMALL, tw), FontStyle.SMALL, tx, base + 12f, Theme.SUBTEXT);

        // Controls: up, down, gear, toggle.
        float tgx = x + w - 8f - ToggleSwitch.WIDTH;
        ToggleSwitch t = toggles.computeIfAbsent(e.id, k -> new ToggleSwitch(() -> Packs.get().enabled(e), v -> Packs.get().setEnabled(e, v)));
        t.setBounds(tgx, y + (ROW_H - ToggleSwitch.HEIGHT) * 0.5f, ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
        t.render(ctx, mouseX, mouseY, delta);
        float cy = y + ROW_H * 0.5f;
        gear(ctx, tgx - 16f, cy, mouseX, mouseY, e.builtin() ? "Options and tinter" : "Tinter",
                () -> screen.navigate(new PackSettingsPage(screen, e)));
        arrow(ctx, tgx - 52f, cy, true, index > 0, mouseX, mouseY, () -> packs.move(e, -1));
        arrow(ctx, tgx - 36f, cy, false, index < count - 1, mouseX, mouseY, () -> packs.move(e, 1));
        hits.add(new Hit(x, y, w, ROW_H, () -> packs.setEnabled(e, !on)));
    }

    private static String kindLabel(PackDef d) {
        return switch (d.kind()) {
            case THEME -> "Theme";
            case WEAPONS -> "Weapons";
            case SPEARMACE -> "Preset";
        };
    }

    private void drawThumb(DrawContext ctx, Packs.Entry e, float bx, float by) {
        if (e.builtin()) {
            int[] sw = e.def.swatch();
            float third = THUMB / 3f;
            Shapes.rect(ctx, bx, by, THUMB, THUMB, 6f, sw[0]);
            Shapes.gradientH(ctx, bx + 4f, by + 4f, THUMB - 8f, THUMB - 8f, 4f, sw[1], sw[2]);
            Shapes.circle(ctx, bx + THUMB - third * 0.9f, by + third * 0.9f, 3f, 0xCCFFFFFF);
        } else if (Packs.get().thumbnail(e) != null) {
            Shapes.rect(ctx, bx, by, THUMB, THUMB, 6f, 0x30000000);
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, e.thumbnail, (int) bx, (int) by, 0f, 0f, (int) THUMB, (int) THUMB,
                    e.thumbW, e.thumbH, e.thumbW, e.thumbH);
        } else {
            Shapes.rect(ctx, bx, by, THUMB, THUMB, 6f, 0x30000000);
            Icons.layers(ctx, bx + THUMB * 0.5f, by + THUMB * 0.5f, 14f, Theme.SUBTEXT);
        }
    }

    private void gear(DrawContext ctx, float gx, float gy, float mouseX, float mouseY, String tip, Runnable action) {
        boolean ho = mouseY >= listTop && mouseY < listBottom && over(gx - 8f, gy - 8f, 16f, 16f, mouseX, mouseY);
        if (ho) {
            Shapes.circle(ctx, gx, gy, 9f, 0x18FFFFFF);
            screen.tooltip(tip);
        }
        Icons.gear(ctx, gx, gy, 10f, ho ? Theme.TEXT : Theme.SUBTEXT);
        hits.add(0, new Hit(gx - 8f, gy - 8f, 16f, 16f, action));
    }

    private void arrow(DrawContext ctx, float ax, float ay, boolean up, boolean active, float mouseX, float mouseY, Runnable action) {
        boolean ho = active && mouseY >= listTop && mouseY < listBottom && over(ax - 7f, ay - 8f, 14f, 16f, mouseX, mouseY);
        if (ho) {
            Shapes.circle(ctx, ax, ay, 8f, 0x18FFFFFF);
            screen.tooltip(up ? "Move up (higher priority)" : "Move down");
        }
        int c = !active ? ColorUtil.fade(Theme.SUBTEXT, 0.3f) : ho ? Theme.TEXT : Theme.SUBTEXT;
        float s = 3.2f;
        float d = up ? -1f : 1f;
        Shapes.line(ctx, ax - s, ay - d * s * 0.5f, ax, ay + d * s * 0.5f, 1.4f, c);
        Shapes.line(ctx, ax, ay + d * s * 0.5f, ax + s, ay - d * s * 0.5f, 1.4f, c);
        hits.add(0, new Hit(ax - 7f, ay - 8f, 14f, 16f, active ? action : () -> {
        }));
    }

    private static boolean over(float x, float y, float w, float h, float mx, float my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (button == 0 && (folder.mouseClicked(mouseX, mouseY, button) || reload.mouseClicked(mouseX, mouseY, button))) {
            return true;
        }
        if (button != 0 || mouseY < listTop || mouseY >= listBottom) {
            return false;
        }
        for (Hit h : hits) {
            if (h.contains(mouseX, mouseY)) {
                h.action().run();
                return true;
            }
        }
        return false;
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        folder.mouseReleased(mouseX, mouseY, button);
        reload.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (mouseY >= listTop && mouseY < listBottom) {
            scroll.scrollBy(amount);
            return true;
        }
        return false;
    }
}
