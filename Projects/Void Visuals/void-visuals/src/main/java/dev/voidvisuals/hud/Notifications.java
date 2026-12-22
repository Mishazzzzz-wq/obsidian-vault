package dev.voidvisuals.hud;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.UiClock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Small pills in the bottom-right corner of the HUD ("Loaded config ..."). Purely local. */
public final class Notifications {
    private static final int MAX = 4;
    private static final long LIFETIME_MS = 2600L;
    private static final String[] TEXT = new String[MAX];
    private static final long[] BORN = new long[MAX];
    private static int count;

    private Notifications() {
    }

    public static void push(String message) {
        if (count == MAX) {
            System.arraycopy(TEXT, 1, TEXT, 0, MAX - 1);
            System.arraycopy(BORN, 1, BORN, 0, MAX - 1);
            count--;
        }
        TEXT[count] = message;
        BORN[count] = UiClock.nowMs();
        count++;
    }

    public static void render(DrawContext ctx) {
        if (count == 0) {
            return;
        }
        long now = UiClock.nowMs();
        int alive = 0;
        for (int i = 0; i < count; i++) {
            if (now - BORN[i] < LIFETIME_MS) {
                TEXT[alive] = TEXT[i];
                BORN[alive] = BORN[i];
                alive++;
            }
        }
        count = alive;
        MinecraftClient client = MinecraftClient.getInstance();
        TextDraw.setPixelScale((float) client.getWindow().getScaleFactor());
        float right = ctx.getScaledWindowWidth() - 8f;
        float y = ctx.getScaledWindowHeight() - 30f;
        FontStyle font = FontStyle.SMALL_MEDIUM;
        for (int i = count - 1; i >= 0; i--) {
            float age = (now - BORN[i]) / (float) LIFETIME_MS;
            float in = Math.min(1f, age * 10f);
            float out = Math.min(1f, (1f - age) * 6f);
            float a = Math.min(in, out);
            float w = TextDraw.width(TEXT[i], font) + 20f;
            float x = right - w + (1f - in) * 12f;
            Shapes.pushAlpha(a);
            Shapes.rect(ctx, x, y, w, 18f, 9f, 0xE61A160E);
            Shapes.outline(ctx, x, y, w, 18f, 9f, 1f, 0x1AFFFFFF);
            TextDraw.draw(ctx, TEXT[i], font, x + 10f, TextDraw.centerBaseline(font, y + 9f), Theme.TEXT);
            Shapes.popAlpha();
            y -= 22f;
        }
    }
}
