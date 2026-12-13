package dev.voidvisuals.ui.page;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.VVScreen;
import dev.voidvisuals.ui.widget.Icons;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;

/** Simple centered message page, used for sections whose full page isn't built yet. */
public final class PlaceholderPage extends Page {
    private final String title;
    private final String subtitle;
    private final String message;
    private final Icons.Painter icon;

    public PlaceholderPage(VVScreen screen, String title, String subtitle, String message, Icons.Painter icon) {
        super(screen);
        this.title = title;
        this.subtitle = subtitle;
        this.message = message;
        this.icon = icon;
    }

    public static Page cosmetics(VVScreen s) {
        return new PlaceholderPage(s, "Cosmetics", "Hats, capes, wings and more · only you see them",
                "The cosmetics wardrobe is coming in the next update.", Icons::shirt);
    }

    public static Page packs(VVScreen s) {
        return new PlaceholderPage(s, "Packs", "Built-in and imported resource packs",
                "The pack manager is coming in a later update.", Icons::layers);
    }

    public static Page nameswitch(VVScreen s) {
        return new PlaceholderPage(s, "Nameswitch", "Wear any player's skin · only you see it",
                "Nameswitch is coming in a later update.", Icons::user);
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public String subtitle() {
        return subtitle;
    }

    @Override
    protected void renderContent(DrawContext ctx, float mouseX, float mouseY, float delta) {
        float cx = contentX + contentWidth * 0.5f;
        float cy = contentY + contentHeight * 0.42f;
        int accent = Theme.accent();
        Shapes.circle(ctx, cx, cy, 22f, ColorUtil.withAlpha(accent, 0x30));
        Shapes.ring(ctx, cx, cy, 22f, 1f, ColorUtil.withAlpha(accent, 0x60));
        icon.paint(ctx, cx, cy, 18f, Theme.TEXT);
        TextDraw.drawCentered(ctx, TextDraw.ellipsize(message, FontStyle.SMALL_MEDIUM, contentWidth), FontStyle.SMALL_MEDIUM,
                cx, cy + 40f, Theme.SUBTEXT);
    }
}
