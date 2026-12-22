package dev.voidvisuals.ui.page;

import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.CosmeticRegistry;
import dev.voidvisuals.cosmetic.Emotes;
import dev.voidvisuals.cosmetic.Slot;
import dev.voidvisuals.cosmetic.Wardrobe;
import dev.voidvisuals.cosmetic.WeaponType;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.widget.TextAction;
import dev.voidvisuals.ui.widget.KeybindButton;
import dev.voidvisuals.ui.widget.PlayerPreview;
import dev.voidvisuals.ui.widget.ScrollView;
import dev.voidvisuals.ui.widget.SettingRow;
import dev.voidvisuals.ui.widget.TextField;
import dev.voidvisuals.ui.widget.Widget;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The wardrobe: a live player preview on the left; slot tabs, outfits and a grid of cosmetics on
 * the right. Click a tile to wear it (click again to take it off), the gear to restyle it.
 */
public final class CosmeticsPage extends Page {
    private static final float TAB_H = 18f;
    private static final float TILE_H = 40f;
    private static final float GAP = 6f;
    /** Narrowest tile that still shows a name like "Light Crown" next to "Edit". */
    private static final float MIN_TILE_W = 124f;
    /** With less room than this under the tabs, they scroll with the grid instead of staying put. */
    private static final float MIN_GRID_H = 110f;
    private static Slot lastSlot = Slot.HATS;

    private final PlayerPreview preview = new PlayerPreview();
    private final ScrollView scroll = new ScrollView();
    private final TextField outfitName;
    private final Map<String, Animation> hover = new HashMap<>();
    private final List<Hit> hits = new ArrayList<>();
    private Slot slot = lastSlot;
    /** The size slider above the grid on the weapon tabs, null on the others. */
    private SettingRow sizeRow;
    private WeaponType sizeType;

    /** Opens the next wardrobe page on this slot (dev screenshots). */
    public static void showSlot(Slot s) {
        lastSlot = s;
    }
    private float gridTop;
    private float gridBottom;
    /** Height of the tabs and outfits, measured on the last frame. */
    private float headerH;

    private record Hit(float x, float y, float w, float h, Runnable left, Runnable right, boolean scrolled) {
        boolean contains(float mx, float my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public CosmeticsPage(VVScreen screen) {
        super(screen);
        this.outfitName = new TextField(screen, "Outfit name · Enter", 24);
        outfitName.leftInset(4f);
        outfitName.onSubmit(name -> {
            String n = name.trim();
            if (!n.isEmpty()) {
                Wardrobe.get().saveOutfit(n);
                outfitName.setText("");
                screen.toast("Outfit “" + n + "” saved", false);
            }
        });
    }

    @Override
    public String title() {
        return "Cosmetics";
    }

    @Override
    public String subtitle() {
        if (!Modules.COSMETICS.isEnabled()) {
            return "Cosmetics are turned off (Visuals › Cosmetics)";
        }
        dev.voidvisuals.sync.CosmeticSync sync = dev.voidvisuals.sync.CosmeticSync.get();
        return sync.active() ? "Sync: " + sync.status() : "Only you see these · turn on Sync to share";
    }

    @Override
    protected Widget headerWidget() {
        return outfitName;
    }

    @Override
    protected float headerWidgetWidth() {
        return Math.min(190f, panelWidth * 0.3f);
    }

    private Animation anim(String key) {
        return hover.computeIfAbsent(key, k -> new Animation(0f, 130f, Easing.EASE_OUT_QUAD));
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        hits.clear();
        WeaponType weapon = WeaponType.of(slot);
        if (weapon != sizeType) {
            sizeType = weapon;
            sizeRow = weapon == null ? null : SettingRow.of(screen, weapon.sizeSetting());
            if (sizeRow != null) {
                sizeRow.setLast(true);
            }
        }
        preview.weapon(weapon);
        float pw = Math.max(120f, Math.min(210f, contentWidth * 0.36f));
        preview.setBounds(contentX, contentY, pw, contentHeight);
        preview.render(ctx, mouseX, mouseY, delta);

        float rx = contentX + pw + 12f;
        float rw = contentX + contentWidth - rx;
        gridBottom = contentY + contentHeight;
        // As many columns as fit while a tile keeps room for its name and the Edit action.
        int cols = Math.max(1, Math.min(3, (int) ((rw + GAP) / (MIN_TILE_W + GAP))));
        float tileW = (rw - GAP * (cols - 1)) / cols;
        List<Tile> tiles = tiles();
        int rows = (tiles.size() + cols - 1) / cols;
        float sizeH = sizeRow == null ? 0f : sizeRow.animatedHeight() + GAP;
        boolean scrollAll = contentHeight - headerH < MIN_GRID_H;
        float listH = sizeH + rows * (TILE_H + GAP);
        scroll.setSizes(scrollAll ? headerH + listH : listH, scrollAll ? contentHeight : contentHeight - headerH);
        scroll.update();
        float off = scroll.offset();
        float headerTop = scrollAll ? contentY - off : contentY;
        float y = headerTop;
        if (scrollAll) {
            ctx.enableScissor((int) (rx - 4f), (int) contentY, (int) Math.ceil(rx + rw + 4f), (int) Math.ceil(gridBottom));
        }

        // Slot tabs, wrapping onto a second row when narrow.
        float tx = rx;
        for (Slot s : Slot.values()) {
            float w = TextDraw.width(s.label(), FontStyle.SMALL_MEDIUM) + 16f;
            if (tx + w > rx + rw) {
                tx = rx;
                y += TAB_H + 4f;
            }
            boolean on = s == slot;
            boolean worn = s.equippable() && Wardrobe.get().equipped(s) != null;
            Animation h = anim("tab" + s);
            h.animateTo(!on && over(tx, y, w, TAB_H, mouseX, mouseY) ? 1f : 0f);
            int bg = on ? Theme.accent() : ColorUtil.lerp(Theme.CONTROL, Theme.CONTROL_HOVER, h.get());
            Shapes.rect(ctx, tx, y, w, TAB_H, TAB_H * 0.5f, bg);
            TextDraw.drawCentered(ctx, s.label(), FontStyle.SMALL_MEDIUM, tx + w * 0.5f,
                    TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, y + TAB_H * 0.5f), on ? Theme.onAccent() : Theme.TEXT);
            if (worn) {
                Shapes.circle(ctx, tx + w - 5f, y + 4f, 2f, on ? Theme.onAccent() : Theme.accent());
            }
            final Slot target = s;
            hits.add(new Hit(tx, y, w, TAB_H, () -> {
                slot = target;
                lastSlot = target;
                scroll.reset();
            }, null, scrollAll));
            tx += w + 4f;
        }
        y += TAB_H + 8f;

        // Outfits: click to wear, right-click to delete.
        List<Wardrobe.Outfit> outfits = Wardrobe.get().outfits();
        if (!outfits.isEmpty()) {
            TextDraw.draw(ctx, "Outfits", FontStyle.SMALL, rx, TextDraw.centerBaseline(FontStyle.SMALL, y + 8f), Theme.SUBTEXT);
            float ox = rx + TextDraw.width("Outfits", FontStyle.SMALL) + 8f;
            for (Wardrobe.Outfit o : outfits) {
                float w = TextDraw.width(o.name(), FontStyle.SMALL_MEDIUM) + 14f;
                if (ox + w > rx + rw) {
                    break;
                }
                boolean ho = over(ox, y, w, 16f, mouseX, mouseY);
                Shapes.rect(ctx, ox, y, w, 16f, 8f, ho ? Theme.CONTROL_HOVER : Theme.CONTROL);
                Shapes.outline(ctx, ox, y, w, 16f, 8f, 1f, ColorUtil.withAlpha(Theme.accent(), 0x50));
                TextDraw.drawCentered(ctx, o.name(), FontStyle.SMALL_MEDIUM, ox + w * 0.5f,
                        TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, y + 8f), Theme.TEXT);
                if (ho) {
                    screen.tooltip("Click to wear · right-click to delete");
                }
                hits.add(new Hit(ox, y, w, 16f, () -> {
                    Wardrobe.get().wearOutfit(o);
                    screen.toast("Wearing “" + o.name() + "”", false);
                }, () -> {
                    Wardrobe.get().deleteOutfit(o);
                    screen.toast("Outfit deleted", false);
                }, scrollAll));
                ox += w + 4f;
            }
            y += 22f;
        }

        headerH = y - headerTop;
        if (scrollAll) {
            ctx.disableScissor();
        }

        // Size slider and grid.
        gridTop = scrollAll ? contentY : y;
        float listTop = scrollAll ? y : y - off;
        ctx.enableScissor((int) (rx - 4f), (int) gridTop, (int) Math.ceil(rx + rw + 4f), (int) Math.ceil(gridBottom));
        if (sizeRow != null) {
            boolean inGrid = mouseY >= gridTop && mouseY < gridBottom;
            sizeRow.setBounds(rx, listTop, rw, sizeH - GAP);
            sizeRow.render(ctx, mouseX, inGrid ? mouseY : -10000f, delta);
        }
        for (int i = 0; i < tiles.size(); i++) {
            Tile t = tiles.get(i);
            float x = rx + (i % cols) * (tileW + GAP);
            float ty = listTop + sizeH + (i / cols) * (TILE_H + GAP);
            if (ty + TILE_H < gridTop || ty > gridBottom) {
                continue;
            }
            renderTile(ctx, t, x, ty, tileW, mouseX, mouseY);
        }
        ctx.disableScissor();
        scroll.renderBar(ctx, panelWidth - 6f, gridTop, over(rx, gridTop, rw, gridBottom - gridTop, mouseX, mouseY));
        if (slot == Slot.EMOTES) {
            String key = KeybindButton.keyName(Modules.COSMETICS.emoteKey.get());
            TextDraw.drawCentered(ctx, "Hold " + key + " in game for the emote wheel", FontStyle.SMALL,
                    rx + rw * 0.5f, gridBottom - 6f, Theme.SUBTEXT);
        }
    }

    private record Tile(String key, String name, String caption, boolean on, Runnable click, Runnable gear) {
    }

    private List<Tile> tiles() {
        List<Tile> list = new ArrayList<>();
        Wardrobe w = Wardrobe.get();
        if (slot == Slot.EMOTES) {
            for (Emotes.Emote e : Emotes.Emote.values()) {
                boolean playing = Emotes.current() == e;
                list.add(new Tile("emote" + e, e.label(), playing ? "Playing · click to stop" : "Click to play",
                        playing, () -> {
                    if (Emotes.current() == e) {
                        Emotes.stop();
                    } else {
                        Emotes.play(e);
                    }
                }, null));
            }
            return list;
        }
        list.add(new Tile("none" + slot, "None", "Nothing in this slot", w.equipped(slot) == null, () -> w.unequip(slot), null));
        for (Cosmetic c : CosmeticRegistry.inSlot(slot)) {
            boolean on = w.isEquipped(c);
            list.add(new Tile(c.id(), c.name(), w.style(c).material.label(), on, () -> {
                w.toggle(c);
                if (!Modules.COSMETICS.isEnabled() && w.isEquipped(c)) {
                    Modules.COSMETICS.setEnabled(true);
                }
            }, () -> screen.navigate(new CosmeticStylePage(screen, c))));
        }
        return list;
    }

    private void renderTile(DrawContext ctx, Tile t, float x, float y, float w, float mouseX, float mouseY) {
        boolean inGrid = mouseY >= gridTop && mouseY < gridBottom;
        boolean ho = inGrid && over(x, y, w, TILE_H, mouseX, mouseY);
        Animation h = anim("tile" + t.key());
        h.animateTo(ho ? 1f : 0f);
        Animation on = anim("on" + t.key());
        on.animateTo(t.on() ? 1f : 0f);
        float hv = h.get();
        float ov = on.get();
        float lift = hv * 1.5f;
        if (hv > 0.01f) {
            Shapes.shadow(ctx, x + 2f, y + 3f - lift, w - 4f, TILE_H - 2f, Theme.CARD_RADIUS, 6f, ColorUtil.fade(0x70000000, hv));
        }
        int off = ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, hv);
        int onC = ColorUtil.lerp(Theme.CARD_ON, Theme.CARD_ON_HOVER, hv);
        Shapes.rect(ctx, x, y - lift, w, TILE_H, Theme.CARD_RADIUS, ColorUtil.lerp(off, onC, ov));
        Shapes.outline(ctx, x, y - lift, w, TILE_H, Theme.CARD_RADIUS, 1f, ColorUtil.fade(0x0DFFFFFF, 1f - ov));
        float gearZone = t.gear() != null ? TextAction.zone("Edit") : 0f;
        int title = ColorUtil.lerp(Theme.TEXT, Theme.TEXT_DARK, ov);
        int sub = ColorUtil.lerp(Theme.SUBTEXT, Theme.SUBTEXT_DARK, ov);
        float base = y - lift + 10f + FontStyle.SMALL_MEDIUM.capHeight();
        TextDraw.draw(ctx, TextDraw.ellipsize(t.name(), FontStyle.SMALL_MEDIUM, w - 20f - gearZone), FontStyle.SMALL_MEDIUM,
                x + 10f, base, title);
        TextDraw.draw(ctx, TextDraw.ellipsize(t.caption(), FontStyle.SMALL, w - 20f - gearZone), FontStyle.SMALL,
                x + 10f, base + 12f, sub);
        boolean overGear = ho && t.gear() != null && mouseX >= x + w - gearZone;
        if (t.gear() != null) {
            if (overGear) {
                screen.tooltip("Style · colors, material, size");
            }
            TextAction.draw(ctx, "Edit", x + w - 3f, y - lift + TILE_H * 0.5f, overGear ? 1f : 0f,
                    ColorUtil.lerp(0x18FFFFFF, 0x14000000, ov), overGear ? title : sub);
        }
        hits.add(new Hit(x, y, w, TILE_H, overGear ? t.gear() : t.click(), t.gear(), true));
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (preview.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (sizeRow != null && mouseY >= gridTop && mouseY < gridBottom && sizeRow.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        for (Hit h : hits) {
            if (h.scrolled() && (mouseY < gridTop || mouseY >= gridBottom)) {
                continue;
            }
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
        if (sizeRow != null) {
            sizeRow.mouseDragged(mouseX, mouseY, button);
        }
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        preview.mouseReleased(mouseX, mouseY, button);
        if (sizeRow != null) {
            sizeRow.mouseReleased(mouseX, mouseY, button);
        }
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
