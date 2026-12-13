package dev.voidvisuals.ui.page;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.ui.widget.KeybindButton;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.List;
import java.util.function.Supplier;

/** Landing page: the "VV" monogram and four category tiles that lift on hover. */
public final class HomePage extends Page {
    private static final float GAP = 10f;
    private static final float BADGE = 42f;

    private final List<Tile> tiles;

    public HomePage(VVScreen screen) {
        super(screen);
        this.tiles = List.of(
                new Tile("Visuals", () -> categoryCaption(Category.VISUALS), Icons::eye,
                        () -> screen.openSection(dev.voidvisuals.ui.Section.VISUALS)),
                new Tile("PvP", () -> categoryCaption(Category.PVP), Icons::sword,
                        () -> screen.openSection(dev.voidvisuals.ui.Section.PVP)),
                new Tile("Configs", () -> {
                    int n = VoidVisuals.config().saved().entries().size();
                    return n == 1 ? "1 saved setup" : n + " saved setups";
                }, Icons::sliders, () -> screen.openSection(dev.voidvisuals.ui.Section.CONFIGS)),
                new Tile("Settings", () -> "Accent, blur, keys · Ctrl+F searches", Icons::gear,
                        () -> screen.openSection(dev.voidvisuals.ui.Section.SETTINGS)));
    }

    private static String categoryCaption(Category category) {
        List<Module> modules = VoidVisuals.modules().inCategory(category);
        long on = modules.stream().filter(Module::isEnabled).count();
        return modules.size() + " modules · " + on + " on";
    }

    @Override
    public String title() {
        return "Void Visuals";
    }

    @Override
    public String subtitle() {
        return "Purely visual · " + KeybindButton.keyName(VoidVisuals.config().ui().menuKey.get()) + " toggles this menu";
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        float centerX = contentX + contentWidth * 0.5f;
        float top = contentY + 2f;
        int accent = Theme.accent();
        Shapes.shadow(ctx, centerX - BADGE * 0.5f, top + 3f, BADGE, BADGE, 12f, 10f, ColorUtil.withAlpha(accent, 0x55));
        Shapes.gradientV(ctx, centerX - BADGE * 0.5f, top, BADGE, BADGE, 12f,
                ColorUtil.lerp(accent, 0xFFFFFFFF, 0.18f), ColorUtil.lerp(accent, 0xFF000000, 0.35f));
        Shapes.outline(ctx, centerX - BADGE * 0.5f, top, BADGE, BADGE, 12f, 1f, 0x33FFFFFF);
        TextDraw.drawCentered(ctx, "VV", FontStyle.DISPLAY, centerX + 0.5f,
                TextDraw.centerBaseline(FontStyle.DISPLAY, top + BADGE * 0.5f), 0xFFFFFFFF);

        float gridTop = top + BADGE + 14f;
        float gridH = contentY + contentHeight - gridTop;
        float tileW = (contentWidth - GAP) * 0.5f;
        float tileH = (gridH - GAP) * 0.5f;
        for (int i = 0; i < tiles.size(); i++) {
            Tile tile = tiles.get(i);
            float tx = contentX + (i % 2) * (tileW + GAP);
            float ty = gridTop + (i / 2) * (tileH + GAP);
            tile.render(ctx, tx, ty, tileW, tileH, mouseX, mouseY);
        }
    }

    @Override
    protected boolean contentClicked(float mouseX, float mouseY, int button) {
        if (button != 0) {
            return false;
        }
        for (Tile tile : tiles) {
            if (tile.contains(mouseX, mouseY)) {
                tile.action.run();
                return true;
            }
        }
        return false;
    }

    private static final class Tile {
        final String label;
        final Supplier<String> caption;
        final IconPainter icon;
        final Runnable action;
        final Animation hover = new Animation(0f, 150f, Easing.EASE_OUT_CUBIC);
        float x;
        float y;
        float w;
        float h;

        @FunctionalInterface
        interface IconPainter {
            void paint(DrawContext ctx, float cx, float cy, float size, int color);
        }

        Tile(String label, Supplier<String> caption, IconPainter icon, Runnable action) {
            this.label = label;
            this.caption = caption;
            this.icon = icon;
            this.action = action;
        }

        boolean contains(float mx, float my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }

        void render(DrawContext ctx, float tx, float ty, float tw, float th, float mouseX, float mouseY) {
            x = tx;
            y = ty;
            w = tw;
            h = th;
            hover.animateTo(contains(mouseX, mouseY) ? 1f : 0f);
            float t = hover.get();
            float lift = t * 2.5f;
            float dy = ty - lift;
            int accent = Theme.accent();
            Shapes.shadow(ctx, tx + 3f, dy + 6f, tw - 6f, th - 4f, Theme.TILE_RADIUS, 8f + 6f * t, ColorUtil.fade(0x66000000, 0.4f + 0.6f * t));
            Shapes.rect(ctx, tx, dy, tw, th, Theme.TILE_RADIUS, ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, t));
            Shapes.outline(ctx, tx, dy, tw, th, Theme.TILE_RADIUS, 1f,
                    ColorUtil.lerp(0x0DFFFFFF, ColorUtil.withAlpha(accent, 0x66), t));

            float box = 30f;
            float bx = tx + 12f;
            float by = dy + 12f;
            Shapes.rect(ctx, bx, by, box, box, 9f, ColorUtil.lerp(Theme.CONTROL, ColorUtil.withAlpha(accent, 0x40), t));
            icon.paint(ctx, bx + box * 0.5f, by + box * 0.5f, 14f, ColorUtil.lerp(0xFFE6E6EA, 0xFFFFFFFF, t));

            float labelBaseline = dy + th - 25f;
            TextDraw.draw(ctx, label, FontStyle.HEADING, tx + 13f, labelBaseline, Theme.TEXT);
            TextDraw.draw(ctx, TextDraw.ellipsize(caption.get(), FontStyle.SMALL, tw - 44f), FontStyle.SMALL,
                    tx + 13f, labelBaseline + 13f, Theme.SUBTEXT);

            if (t > 0.01f) {
                Shapes.pushAlpha(t);
                Icons.chevronRight(ctx, tx + tw - 18f + t * 2f, dy + th - 22f, 8f, 1.6f, Theme.TEXT);
                Shapes.popAlpha();
            }
        }
    }
}
