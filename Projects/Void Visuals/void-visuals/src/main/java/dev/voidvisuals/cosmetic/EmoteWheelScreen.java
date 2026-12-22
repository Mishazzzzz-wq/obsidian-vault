package dev.voidvisuals.cosmetic;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/**
 * Radial emote picker. Point at an emote and release the wheel key (or click). Releasing in the
 * center cancels; picking the playing emote again stops it.
 */
public final class EmoteWheelScreen extends Screen {
    private static final float RADIUS = 62f;
    private static final float DEAD_ZONE = 18f;
    private final Emotes.Emote[] emotes = Emotes.Emote.values();
    private int hovered = -1;

    public EmoteWheelScreen() {
        super(Text.literal("Emotes"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0x40000000);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Shapes.resetAlpha();
        float cx = width * 0.5f;
        float cy = height * 0.5f;
        float dx = mouseX - cx;
        float dy = mouseY - cy;
        hovered = -1;
        if (dx * dx + dy * dy > DEAD_ZONE * DEAD_ZONE) {
            double a = Math.atan2(dy, dx) + Math.PI / 2 + Math.PI / emotes.length;
            hovered = (int) Math.floor(((a % (Math.PI * 2)) + Math.PI * 2) % (Math.PI * 2) / (Math.PI * 2) * emotes.length);
        }
        Shapes.shadow(ctx, cx - RADIUS - 30f, cy - RADIUS - 26f, (RADIUS + 30f) * 2f, (RADIUS + 30f) * 2f, RADIUS + 30f, 18f, 0x80000000);
        Shapes.circle(ctx, cx, cy, RADIUS + 30f, 0xE614110B);
        Shapes.ring(ctx, cx, cy, RADIUS + 30f, 1f, Theme.PANEL_BORDER);
        int accent = Theme.accent();
        for (int i = 0; i < emotes.length; i++) {
            double a = i * Math.PI * 2 / emotes.length - Math.PI / 2;
            float ex = cx + (float) Math.cos(a) * RADIUS;
            float ey = cy + (float) Math.sin(a) * RADIUS;
            boolean on = i == hovered;
            boolean playing = Emotes.current() == emotes[i];
            Shapes.circle(ctx, ex, ey, on ? 24f : 21f, on ? ColorUtil.withAlpha(accent, 0xD0) : Theme.CARD);
            if (playing) {
                Shapes.ring(ctx, ex, ey, 24f, 1.5f, accent);
            }
            TextDraw.drawCentered(ctx, emotes[i].label(), FontStyle.SMALL_MEDIUM, ex,
                    TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, ey), on ? Theme.onAccent() : Theme.TEXT);
        }
        String hint = hovered < 0 ? "Point at an emote" : (Emotes.current() == emotes[hovered] ? "Stop" : emotes[hovered].label());
        TextDraw.drawCentered(ctx, hint, FontStyle.SMALL, cx, TextDraw.centerBaseline(FontStyle.SMALL, cy), Theme.SUBTEXT);
    }

    private void pick() {
        if (hovered >= 0) {
            if (Emotes.current() == emotes[hovered]) {
                Emotes.stop();
            } else {
                Emotes.play(emotes[hovered]);
            }
        }
        close();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        pick();
        return true;
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        if (input.key() == Modules.COSMETICS.emoteKey.get()) {
            pick();
            return true;
        }
        return super.keyReleased(input);
    }
}
