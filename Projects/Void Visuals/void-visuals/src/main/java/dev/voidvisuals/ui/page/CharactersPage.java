package dev.voidvisuals.ui.page;

import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterRenderer;
import dev.voidvisuals.character.Characters;
import dev.voidvisuals.character.ImportedCharacter;
import dev.voidvisuals.cosmetic.GuiMesh;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.ui.widget.PillButton;
import dev.voidvisuals.ui.widget.PlayerPreview;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.util.ColorUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;

/**
 * Characters: pick a 3D model that replaces how your own player looks (only on your screen).
 * Built-in originals plus anything dropped into config/voidvisuals/characters/ as a .bbmodel or
 * .geo.json with its PNG. Click a tile to wear it, the gear for its settings.
 */
public final class CharactersPage extends Page {
    private static final float TILE_H = 58f;
    private static final float THUMB_W = 42f;
    private static final float GAP = 6f;

    private final PlayerPreview preview = new PlayerPreview();
    private final ScrollView scroll = new ScrollView();
    private final GuiMesh thumb = new GuiMesh();
    private final Map<String, Animation> hover = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private final PillButton folder;
    private final PillButton reload;
    private float gridTop;
    private float gridBottom;

    private record Hit(float x, float y, float w, float h, Runnable left, Runnable right) {
        boolean contains(float mx, float my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public CharactersPage(VVScreen screen) {
        super(screen);
        this.folder = new PillButton("Open folder", PillButton.Kind.NEUTRAL, () -> Characters.get().openFolder());
        this.reload = new PillButton(() -> Characters.get().scanning() ? "Loading…" : "Reload", PillButton.Kind.NEUTRAL, () -> {
            Characters.get().rescan();
            screen.toast("Reloading characters", false);
        }).icon((ctx, cx, cy, color) -> Icons.reset(ctx, cx, cy, 9f, color));
        Characters.get().rescan();
    }

    @Override
    public String title() {
        return "Characters";
    }

    @Override
    public String subtitle() {
        CharacterModel c = Characters.get().active();
        return (c == null ? "Wearing your own skin" : "Wearing " + c.name()) + " · only you can see this";
    }

    private Animation anim(String key) {
        return hover.computeIfAbsent(key, k -> new Animation(0f, 130f, Easing.EASE_OUT_QUAD));
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        hits.clear();
        float pw = Math.max(120f, Math.min(210f, contentWidth * 0.36f));
        preview.setBounds(contentX, contentY, pw, contentHeight);
        preview.render(ctx, mouseX, mouseY, delta);

        float rx = contentX + pw + 12f;
        float rw = contentX + contentWidth - rx;
        float y = contentY;

        // Tool row: folder status on the left, buttons on the right.
        float fw = folder.preferredWidth() + 6f;
        float lw = reload.preferredWidth() + 8f;
        folder.setBounds(rx + rw - fw, y, fw, PillButton.HEIGHT);
        reload.setBounds(rx + rw - fw - 6f - lw, y, lw, PillButton.HEIGHT);
        folder.render(ctx, mouseX, mouseY, delta);
        reload.render(ctx, mouseX, mouseY, delta);
        String status = Characters.get().status();
        TextDraw.draw(ctx, TextDraw.ellipsize("Import: drop .bbmodel or .geo.json + PNG into the folder"
                        + (status.isEmpty() ? "" : " · " + status), FontStyle.SMALL, rw - fw - lw - 18f),
                FontStyle.SMALL, rx, TextDraw.centerBaseline(FontStyle.SMALL, y + PillButton.HEIGHT * 0.5f), Theme.SUBTEXT);
        y += PillButton.HEIGHT + 8f;

        gridTop = y;
        gridBottom = contentY + contentHeight;
        int cols = Math.max(1, Math.min(3, (int) ((rw + GAP) / (190f + GAP))));
        float tileW = (rw - GAP * (cols - 1)) / cols;
        List<CharacterModel> list = new ArrayList<>();
        list.add(null);
        list.addAll(Characters.get().all());
        int rows = (list.size() + cols - 1) / cols;
        scroll.setSizes(rows * (TILE_H + GAP), gridBottom - gridTop);
        scroll.update();
        float off = scroll.offset();
        ctx.enableScissor((int) (rx - 4f), (int) gridTop, (int) Math.ceil(rx + rw + 4f), (int) Math.ceil(gridBottom));
        for (int i = 0; i < list.size(); i++) {
            float x = rx + (i % cols) * (tileW + GAP);
            float ty = gridTop + (i / cols) * (TILE_H + GAP) - off;
            if (ty + TILE_H < gridTop || ty > gridBottom) {
                continue;
            }
            renderTile(ctx, list.get(i), x, ty, tileW, mouseX, mouseY);
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, gridTop, over(rx, gridTop, rw, gridBottom - gridTop, mouseX, mouseY));
    }

    private void renderTile(DrawContext ctx, CharacterModel c, float x, float y, float w, float mouseX, float mouseY) {
        Characters chars = Characters.get();
        boolean on = chars.active() == c;
        String key = c == null ? "none" : c.id();
        boolean inGrid = mouseY >= gridTop && mouseY < gridBottom;
        boolean ho = inGrid && over(x, y, w, TILE_H, mouseX, mouseY);
        Animation h = anim("tile" + key);
        h.animateTo(ho ? 1f : 0f);
        Animation onA = anim("on" + key);
        onA.animateTo(on ? 1f : 0f);
        float hv = h.get();
        float ov = onA.get();
        float lift = hv * 1.5f;
        float ty = y - lift;
        if (hv > 0.01f) {
            Shapes.shadow(ctx, x + 2f, y + 3f - lift, w - 4f, TILE_H - 2f, Theme.CARD_RADIUS, 6f, ColorUtil.fade(0x70000000, hv));
        }
        int offC = ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, hv);
        int onC = ColorUtil.lerp(Theme.CARD_ON, Theme.CARD_ON_HOVER, hv);
        Shapes.rect(ctx, x, ty, w, TILE_H, Theme.CARD_RADIUS, ColorUtil.lerp(offC, onC, ov));
        Shapes.outline(ctx, x, ty, w, TILE_H, Theme.CARD_RADIUS, 1f, ColorUtil.fade(0x0DFFFFFF, 1f - ov));

        // Thumbnail.
        float bx = x + 6f;
        float by = ty + 6f;
        float bh = TILE_H - 12f;
        Shapes.rect(ctx, bx, by, THUMB_W, bh, 6f, ColorUtil.lerp(0x22000000, 0x30000000, ov));
        if (c != null) {
            float scale = bh / 2.3f;
            float spin = ho ? UiClock.nowSeconds() * 1.6f : -0.5f;
            thumb.begin(bx + THUMB_W * 0.5f, by + bh - 3f, scale, spin, 0.12f, -1e9f);
            CharacterRenderer.renderStill(thumb, c, UiClock.nowSeconds(), false);
            thumb.submit(ctx, (int) bx, (int) by, (int) Math.ceil(bx + THUMB_W), (int) Math.ceil(by + bh));
        } else {
            Icons.user(ctx, bx + THUMB_W * 0.5f, by + bh * 0.5f, 16f, ColorUtil.lerp(Theme.SUBTEXT, Theme.SUBTEXT_DARK, ov));
        }

        float gearZone = c != null ? 26f : 0f;
        float tx = bx + THUMB_W + 8f;
        float tw = x + w - tx - 8f - gearZone;
        int title = ColorUtil.lerp(Theme.TEXT, Theme.TEXT_DARK, ov);
        int sub = ColorUtil.lerp(Theme.SUBTEXT, Theme.SUBTEXT_DARK, ov);
        String name = c == null ? "None" : c.name();
        String caption;
        if (c == null) {
            caption = "Your own skin";
        } else if (c instanceof ImportedCharacter ic) {
            caption = "Imported · " + ic.bones().size() + " bones";
        } else {
            caption = c.description();
        }
        float base = ty + TILE_H * 0.5f - 2f;
        TextDraw.draw(ctx, TextDraw.ellipsize(name, FontStyle.SMALL_MEDIUM, tw), FontStyle.SMALL_MEDIUM, tx, base, title);
        TextDraw.draw(ctx, TextDraw.ellipsize(caption, FontStyle.SMALL, tw), FontStyle.SMALL, tx, base + 12f, sub);

        boolean overGear = ho && c != null && mouseX >= x + w - gearZone;
        Runnable gear = c == null ? null : () -> screen.navigate(new CharacterSettingsPage(screen, c));
        if (c != null) {
            float gx = x + w - 14f;
            float gy = ty + TILE_H * 0.5f;
            if (overGear) {
                Shapes.circle(ctx, gx, gy, 9f, ColorUtil.lerp(0x18FFFFFF, 0x14000000, ov));
                screen.tooltip(c.imported() ? "Settings · tint, scale, bone mapping" : "Settings · colors, scale, armor");
            }
            Icons.gear(ctx, gx, gy, 10f, overGear ? title : sub);
        }
        Runnable click = () -> {
            chars.setActive(on ? null : c);
            if (!on && c != null) {
                screen.toast("Now playing as " + c.name(), false);
            }
        };
        hits.add(new Hit(x, y, w, TILE_H, overGear ? gear : click, gear));
    }

    private static boolean over(float x, float y, float w, float h, float mx, float my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (preview.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && (folder.mouseClicked(mouseX, mouseY, button) || reload.mouseClicked(mouseX, mouseY, button))) {
            return true;
        }
        if (mouseY < gridTop || mouseY >= gridBottom) {
            return false;
        }
        for (Hit h : hits) {
            if (h.contains(mouseX, mouseY)) {
                Runnable r = button == 1 ? h.right() : (button == 0 ? h.left() : null);
                if (r != null) {
                    r.run();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        super.mouseDragged(mouseX, mouseY, button);
        preview.mouseDragged(mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        preview.mouseReleased(mouseX, mouseY, button);
        folder.mouseReleased(mouseX, mouseY, button);
        reload.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (preview.mouseScrolled(mouseX, mouseY, amount)) {
            return true;
        }
        if (mouseY >= gridTop && mouseY < gridBottom) {
            scroll.scrollBy(amount);
            return true;
        }
        return false;
    }
}
