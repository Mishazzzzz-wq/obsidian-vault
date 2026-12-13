package dev.voidvisuals.ui.widget;

import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

import java.util.function.Consumer;

/**
 * Module card in the responsive 2–3 column grid, with an icon and a gear button. Dark when off, light with dark text when on; the colors
 * cross-fade over ~150 ms. Left-click toggles, right-click or the arrow opens the settings page.
 * Position and visibility are animated so filtering re-flows the grid smoothly.
 */
public final class ModuleCard extends Widget {
    public static final float HEIGHT = 50f;
    private static final float ARROW_ZONE = 30f;

    private final Module module;
    private final Consumer<Module> openSettings;
    private final Icons.Painter icon;
    private final Animation on;
    private final Animation hover = new Animation(0f, 130f, Easing.EASE_OUT_QUAD);
    private final Animation arrowHover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
    private final Animation posX = new Animation(0f, 220f, Easing.EASE_OUT_CUBIC);
    private final Animation posY = new Animation(0f, 220f, Easing.EASE_OUT_CUBIC);
    private final Animation shown = new Animation(1f, 180f, Easing.EASE_OUT_CUBIC);
    private boolean placed;

    public ModuleCard(Module module, Consumer<Module> openSettings) {
        this.module = module;
        this.openSettings = openSettings;
        this.icon = Icons.forModule(module);
        this.on = new Animation(module.isEnabled() ? 1f : 0f, 150f, Easing.EASE_OUT_QUAD);
    }

    public Module module() {
        return module;
    }

    /** Moves the card to its grid slot; the first placement snaps, later ones glide. */
    public void place(float targetX, float targetY, float w, boolean visible) {
        if (!placed) {
            posX.snap(targetX);
            posY.snap(targetY);
            shown.snap(visible ? 1f : 0f);
            placed = true;
        } else {
            posX.animateTo(targetX);
            posY.animateTo(targetY);
        }
        shown.animateTo(visible ? 1f : 0f);
        setBounds(posX.get(), posY.get(), w, HEIGHT);
    }

    public boolean isShown() {
        return shown.get() > 0.01f;
    }

    public boolean isTargetVisible() {
        return shown.target() > 0.5f;
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        float vis = shown.get();
        if (vis <= 0.01f) {
            return;
        }
        boolean over = isTargetVisible() && isMouseOver(mouseX, mouseY);
        on.animateTo(module.isEnabled() ? 1f : 0f);
        hover.animateTo(over ? 1f : 0f);
        arrowHover.animateTo(over && mouseX >= x + width - ARROW_ZONE ? 1f : 0f);
        float t = on.get();
        float h = hover.get();
        float lift = h * 2f;
        float scale = 0.96f + 0.04f * vis;

        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x + width * 0.5f, y + height * 0.5f - lift);
        m.scale(scale, scale);
        m.translate(-width * 0.5f, -height * 0.5f);
        Shapes.pushAlpha(vis);

        if (h > 0f) {
            Shapes.shadow(ctx, 2f, 4f, width - 4f, height - 2f, Theme.CARD_RADIUS, 6f, ColorUtil.fade(0x70000000, h));
        }
        int off = ColorUtil.lerp(Theme.CARD, Theme.CARD_HOVER, h);
        int onColor = ColorUtil.lerp(Theme.CARD_ON, Theme.CARD_ON_HOVER, h);
        Shapes.rect(ctx, 0f, 0f, width, height, Theme.CARD_RADIUS, ColorUtil.lerp(off, onColor, t));
        Shapes.outline(ctx, 0f, 0f, width, height, Theme.CARD_RADIUS, 1f, ColorUtil.fade(0x0DFFFFFF, 1f - t));

        float box = 26f;
        float bx = 11f;
        float by = (height - box) * 0.5f;
        int boxOff = ColorUtil.lerp(Theme.CONTROL, ColorUtil.withAlpha(Theme.accent(), 0x3A), h);
        Shapes.rect(ctx, bx, by, box, box, 8f, ColorUtil.lerp(boxOff, 0xFF111114, t));
        icon.paint(ctx, bx + box * 0.5f, by + box * 0.5f, 12f, ColorUtil.lerp(0xFFE6E6EA, 0xFFFFFFFF, Math.max(h, t)));

        float textLeft = bx + box + 10f;
        float textRight = width - ARROW_ZONE - 4f;
        int title = ColorUtil.lerp(Theme.TEXT, Theme.TEXT_DARK, t);
        int sub = ColorUtil.lerp(Theme.SUBTEXT, Theme.SUBTEXT_DARK, t);
        float nameBaseline = 11.5f + FontStyle.LABEL.capHeight();
        TextDraw.draw(ctx, TextDraw.ellipsize(module.name(), FontStyle.LABEL, textRight - textLeft), FontStyle.LABEL,
                textLeft, nameBaseline, title);
        TextDraw.draw(ctx, TextDraw.ellipsize(module.description(), FontStyle.SMALL, textRight - textLeft), FontStyle.SMALL,
                textLeft, nameBaseline + 13f, sub);

        float ax = width - ARROW_ZONE * 0.5f - 3f;
        float ay = height * 0.5f;
        float ah = arrowHover.get();
        if (ah > 0f) {
            int ring = ColorUtil.lerp(0x18FFFFFF, 0x14000000, t);
            Shapes.circle(ctx, ax, ay, 10f, ColorUtil.fade(ring, ah));
        }
        var gm = ctx.getMatrices();
        gm.pushMatrix();
        gm.translate(ax, ay);
        gm.rotate(ah * 0.8f);
        Icons.gear(ctx, 0f, 0f, 11f, ColorUtil.lerp(sub, title, ah));
        gm.popMatrix();

        Shapes.popAlpha();
        m.popMatrix();
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!isTargetVisible() || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        if (button == 1 || (button == 0 && mouseX >= x + width - ARROW_ZONE)) {
            openSettings.accept(module);
            return true;
        }
        if (button == 0) {
            module.toggle();
            return true;
        }
        return false;
    }
}
