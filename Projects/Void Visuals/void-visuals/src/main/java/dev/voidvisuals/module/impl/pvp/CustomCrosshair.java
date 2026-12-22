package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/**
 * Replaces the vanilla crosshair sprite with a configurable one. Drawn only where vanilla would draw
 * its crosshair (first person, not hidden), so it never adds information vanilla doesn't show.
 */
public final class CustomCrosshair extends Module {
    private static final String CROSS = "Cross";
    private static final String DOT = "Dot";
    private static final String CIRCLE = "Circle";
    private static final String PLUS_DOT = "Plus Dot";
    private static final String X = "X";

    private final ModeSetting style = addSetting(new ModeSetting("Style", "Crosshair shape", CROSS, List.of(CROSS, DOT, CIRCLE, PLUS_DOT, X)));
    private final NumberSetting size = addSetting(new NumberSetting("Size", "Arm length", 5, 1, 15, 0.5).suffix(" px"));
    private final NumberSetting gap = addSetting(new NumberSetting("Gap", "Space in the middle", 2, 0, 10, 0.5).suffix(" px"));
    private final NumberSetting thickness = addSetting(new NumberSetting("Thickness", "Line thickness", 1.5, 0.5, 5, 0.25).suffix(" px"));
    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Color source", ColorUtil.MODE_CUSTOM,
            List.of(ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW)));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Crosshair color", 0xF2FFFFFF)
            .visibleWhen(() -> colorMode.get().equals(ColorUtil.MODE_CUSTOM)));
    private final BooleanSetting outline = addSetting(new BooleanSetting("Outline", "Dark outline for contrast", true));
    private final ColorSetting outlineColor = addSetting(new ColorSetting("Outline Color", "Outline color", 0xB0000000)
            .visibleWhen(outline::get));
    private final BooleanSetting hitIndicator = addSetting(new BooleanSetting("Hit Indicator", "Flash a marker when you hit", true));
    private final ColorSetting hitColor = addSetting(new ColorSetting("Hit Color", "Hit marker color", 0xFFFF5555)
            .visibleWhen(hitIndicator::get));
    private final BooleanSetting dynamicGap = addSetting(new BooleanSetting("Dynamic Gap", "Open up while moving and after attacks", true));
    private final BooleanSetting cooldownBar = addSetting(new BooleanSetting("Cooldown Bar", "Attack cooldown bar under the crosshair", false));

    private long lastHitAt;
    private float spread;
    private long lastFrame = System.nanoTime();

    public CustomCrosshair() {
        super("Custom Crosshair", "Cross, dot, circle and more with a hit indicator", Category.PVP, true);
        VoidVisuals.events().subscribe(Events.Attack.class, e -> {
            if (isEnabled()) {
                lastHitAt = System.currentTimeMillis();
                if (dynamicGap.get()) {
                    spread = Math.min(6f, spread + 3f);
                }
            }
        });
    }

    /** Draws the crosshair at the screen center. Called in place of the vanilla sprite. */
    public void render(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        float cx = ctx.getScaledWindowWidth() / 2f;
        float cy = ctx.getScaledWindowHeight() / 2f;
        ClientPlayerEntity player = client.player;
        float moving = 0f;
        if (dynamicGap.get() && player != null) {
            double vx = player.getX() - player.lastX;
            double vz = player.getZ() - player.lastZ;
            moving = (float) Math.min(1.0, Math.sqrt(vx * vx + vz * vz) / 0.28) * 2.5f;
            if (!player.isOnGround()) {
                moving += 1.5f;
            }
        }
        spread = Math.max(0f, spread - dt * 14f);
        float gapPx = gap.get().floatValue() + moving + spread;
        float len = size.get().floatValue();
        float t = thickness.get().floatValue();
        int c = ColorUtil.resolve(colorMode, color, 0f);
        int o = outlineColor.get();
        boolean ol = outline.get();
        switch (style.get()) {
            case DOT -> dot(ctx, cx, cy, Math.max(1f, t * 1.2f), c, ol, o);
            case CIRCLE -> {
                float r = gapPx + len * 0.6f;
                if (ol) {
                    Shapes.ring(ctx, cx, cy, r, t + 1.5f, o);
                }
                Shapes.ring(ctx, cx, cy, r, t, c);
                dot(ctx, cx, cy, Math.max(0.75f, t * 0.6f), c, ol, o);
            }
            case PLUS_DOT -> {
                cross(ctx, cx, cy, gapPx + 1.5f, len, t, c, ol, o, false);
                dot(ctx, cx, cy, Math.max(0.9f, t * 0.8f), c, ol, o);
            }
            case X -> cross(ctx, cx, cy, gapPx, len, t, c, ol, o, true);
            default -> cross(ctx, cx, cy, gapPx, len, t, c, ol, o, false);
        }
        if (hitIndicator.get()) {
            long age = System.currentTimeMillis() - lastHitAt;
            if (age < 320) {
                float a = 1f - age / 320f;
                float d = gapPx + 3f + (1f - a) * 3f;
                int hc = ColorUtil.fade(hitColor.get(), a);
                for (int i = 0; i < 4; i++) {
                    float sx = (i & 1) == 0 ? -1f : 1f;
                    float sy = (i & 2) == 0 ? -1f : 1f;
                    Shapes.line(ctx, cx + sx * d, cy + sy * d, cx + sx * (d + 4f), cy + sy * (d + 4f), 1.5f, hc);
                }
            }
        }
        if (cooldownBar.get() && player != null) {
            float progress = MathHelper.clamp(player.getAttackCooldownProgress(0f), 0f, 1f);
            if (progress < 1f) {
                float w = 18f;
                float y = cy + len + gapPx + 6f;
                Shapes.rect(ctx, cx - w / 2f, y, w, 2.5f, 1.25f, 0x80000000);
                Shapes.rect(ctx, cx - w / 2f, y, w * progress, 2.5f, 1.25f, c);
            }
        }
    }

    private static void dot(DrawContext ctx, float cx, float cy, float r, int c, boolean outline, int o) {
        if (outline) {
            Shapes.circle(ctx, cx, cy, r + 0.9f, o);
        }
        Shapes.circle(ctx, cx, cy, r, c);
    }

    private static void cross(DrawContext ctx, float cx, float cy, float gap, float len, float t, int c,
                              boolean outline, int o, boolean diagonal) {
        for (int i = 0; i < 4; i++) {
            float dx;
            float dy;
            if (diagonal) {
                dx = (i & 1) == 0 ? -0.7071f : 0.7071f;
                dy = (i & 2) == 0 ? -0.7071f : 0.7071f;
            } else {
                dx = i == 0 ? -1f : i == 1 ? 1f : 0f;
                dy = i == 2 ? -1f : i == 3 ? 1f : 0f;
            }
            float x1 = cx + dx * gap;
            float y1 = cy + dy * gap;
            float x2 = cx + dx * (gap + len);
            float y2 = cy + dy * (gap + len);
            if (outline) {
                Shapes.line(ctx, x1 - dx * 0.8f, y1 - dy * 0.8f, x2 + dx * 0.8f, y2 + dy * 0.8f, t + 1.6f, o);
            }
            Shapes.line(ctx, x1, y1, x2, y2, t, c);
        }
    }
}
