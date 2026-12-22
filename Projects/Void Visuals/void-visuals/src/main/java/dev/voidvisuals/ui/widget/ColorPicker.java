package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

/**
 * Inline color editor: saturation/value square, hue bar, alpha bar, hex input, a chroma
 * (rainbow) toggle and a row of saved swatches. HSV is kept locally so the hue survives fully desaturated or black colors.
 */
public final class ColorPicker extends Widget {
    public static final float HEIGHT = 174f;
    private static final float SWATCH = 13f;
    private static final int MAX_SWATCHES = 16;
    private static final float SV_HEIGHT = 78f;
    private static final float BAR = 8f;
    private static final float GAP = 9f;
    private static final int[] HUE_STOPS = {
            0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
    };

    private enum Drag { NONE, SV, HUE, ALPHA }

    private final ColorSetting setting;
    private final TextField hex;
    private final ToggleSwitch chroma;
    private final boolean withChroma;
    private final float[] hsv = new float[3];
    private int alpha;
    private int lastSeen;
    private Drag drag = Drag.NONE;

    public ColorPicker(UiHost host, ColorSetting setting) {
        this(host, setting, true);
    }

    /** @param withChroma whether to offer the rainbow switch */
    public ColorPicker(UiHost host, ColorSetting setting, boolean withChroma) {
        this.withChroma = withChroma;
        this.setting = setting;
        this.hex = new TextField(host, "#AARRGGBB", 9)
                .filter(c -> c == '#' || Character.digit(c, 16) >= 0)
                .onChange(this::onHexTyped)
                .onSubmit(this::onHexTyped);
        this.chroma = new ToggleSwitch(setting::chroma, setting::setChroma);
        pull();
    }

    /** Reloads HSV from the setting when something else changed it. */
    private void pull() {
        int c = setting.get();
        lastSeen = c;
        float hue = hsv[0];
        ColorUtil.rgbToHsv(c, hsv);
        if (hsv[1] == 0f || hsv[2] == 0f) {
            hsv[0] = hue;
        }
        alpha = ColorUtil.alpha(c);
        if (!hex.isFocused()) {
            hex.setText(ColorSetting.toHex(c));
        }
    }

    private void push() {
        int rgb = ColorUtil.hsvToRgb(hsv[0], hsv[1], hsv[2]);
        int c = ColorUtil.withAlpha(rgb, alpha);
        lastSeen = c;
        setting.set(c);
        if (!hex.isFocused()) {
            hex.setText(ColorSetting.toHex(c));
        }
    }

    private void onHexTyped(String value) {
        Integer parsed = ColorSetting.parseHex(value);
        if (parsed != null) {
            setting.set(parsed);
            float hue = hsv[0];
            ColorUtil.rgbToHsv(parsed, hsv);
            if (hsv[1] == 0f || hsv[2] == 0f) {
                hsv[0] = hue;
            }
            alpha = ColorUtil.alpha(parsed);
            lastSeen = parsed;
        }
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        if (setting.get() != lastSeen) {
            pull();
        }
        float cy = y;
        // Saturation / value square on top of the pure hue.
        int hueColor = ColorUtil.hsvToRgb(hsv[0], 1f, 1f);
        Shapes.rect(ctx, x, cy, width, SV_HEIGHT, 6f, hueColor);
        Shapes.gradientH(ctx, x, cy, width, SV_HEIGHT, 6f, 0xFFFFFFFF, 0x00FFFFFF);
        Shapes.gradientV(ctx, x, cy, width, SV_HEIGHT, 6f, 0x00000000, 0xFF000000);
        Shapes.outline(ctx, x, cy, width, SV_HEIGHT, 6f, 1f, 0x14FFFFFF);
        float kx = x + hsv[1] * width;
        float ky = cy + (1f - hsv[2]) * SV_HEIGHT;
        Shapes.ring(ctx, kx, ky, 5.5f, 1f, 0x66000000);
        Shapes.ring(ctx, kx, ky, 4.5f, 1.6f, 0xFFFFFFFF);

        // Hue bar: one rounded bar drawn as six gradient slices.
        cy += SV_HEIGHT + GAP;
        float seg = width / 6f;
        for (int i = 0; i < 6; i++) {
            Shapes.slice(ctx, x, cy, width, BAR, BAR * 0.5f, x + seg * i, x + seg * (i + 1), HUE_STOPS[i], HUE_STOPS[i + 1]);
        }
        knob(ctx, x + hsv[0] * width, cy + BAR * 0.5f, hueColor);

        // Alpha bar over a checkerboard.
        cy += BAR + GAP;
        int rgb = ColorUtil.hsvToRgb(hsv[0], hsv[1], hsv[2]);
        Shapes.checker(ctx, x, cy, width, BAR, BAR * 0.5f, 4f);
        Shapes.gradientH(ctx, x, cy, width, BAR, BAR * 0.5f, rgb & 0x00FFFFFF, rgb | 0xFF000000);
        knob(ctx, x + alpha / 255f * width, cy + BAR * 0.5f, ColorUtil.withAlpha(rgb, alpha));

        // Hex input and chroma toggle.
        cy += BAR + GAP + 2f;
        hex.setBounds(x, cy, 96f, 20f);
        hex.render(ctx, mouseX, mouseY, delta);
        if (withChroma) {
            float toggleX = x + width - ToggleSwitch.WIDTH;
            chroma.setBounds(toggleX, cy + (20f - ToggleSwitch.HEIGHT) * 0.5f, ToggleSwitch.WIDTH, ToggleSwitch.HEIGHT);
            chroma.render(ctx, mouseX, mouseY, delta);
            FontStyle font = FontStyle.SMALL_MEDIUM;
            TextDraw.drawRight(ctx, "Chroma", font, toggleX - 8f, TextDraw.centerBaseline(font, cy + 10f), Theme.SUBTEXT);
        }

        // Saved swatches: "+" stores the current color, click applies, right-click removes.
        float sy = swatchTop() + SWATCH * 0.5f;
        float sx = x + SWATCH * 0.5f;
        boolean overPlus = Math.abs(mouseX - sx) <= SWATCH * 0.5f && Math.abs(mouseY - sy) <= SWATCH * 0.5f;
        Shapes.circle(ctx, sx, sy, SWATCH * 0.5f, overPlus ? Theme.CONTROL_HOVER : Theme.CONTROL);
        TextDraw.drawCentered(ctx, "+", FontStyle.SMALL_MEDIUM, sx, TextDraw.centerBaseline(FontStyle.SMALL_MEDIUM, sy), Theme.TEXT);
        java.util.List<Integer> saved = dev.voidvisuals.VoidVisuals.config().ui().swatches;
        for (int i = 0; i < saved.size(); i++) {
            float cx = swatchX(i);
            if (cx + SWATCH * 0.5f > x + width) {
                break;
            }
            int c = saved.get(i);
            Shapes.checker(ctx, cx - SWATCH * 0.5f, sy - SWATCH * 0.5f, SWATCH, SWATCH, SWATCH * 0.5f, 3f);
            Shapes.circle(ctx, cx, sy, SWATCH * 0.5f, c);
            Shapes.ring(ctx, cx, sy, SWATCH * 0.5f, 1f, c == setting.get() ? 0xFFFFFFFF : 0x22FFFFFF);
        }
    }

    private float swatchTop() {
        return y + SV_HEIGHT + GAP + BAR + GAP + BAR + GAP + 2f + 20f + GAP;
    }

    private float swatchX(int index) {
        return x + SWATCH * 0.5f + (index + 1) * (SWATCH + 5f);
    }

    private boolean swatchClicked(float mouseX, float mouseY, int button) {
        float top = swatchTop();
        if (mouseY < top || mouseY > top + SWATCH) {
            return false;
        }
        java.util.List<Integer> saved = dev.voidvisuals.VoidVisuals.config().ui().swatches;
        if (button == 0 && mouseX >= x && mouseX <= x + SWATCH) {
            Integer current = setting.get();
            if (!saved.contains(current)) {
                saved.add(0, current);
                while (saved.size() > MAX_SWATCHES) {
                    saved.remove(saved.size() - 1);
                }
                dev.voidvisuals.VoidVisuals.config().markDirty();
            }
            return true;
        }
        for (int i = 0; i < saved.size(); i++) {
            if (Math.abs(mouseX - swatchX(i)) <= SWATCH * 0.5f + 1f) {
                if (button == 1) {
                    saved.remove(i);
                    dev.voidvisuals.VoidVisuals.config().markDirty();
                } else {
                    setting.set(saved.get(i));
                }
                return true;
            }
        }
        return false;
    }

    private static void knob(DrawContext ctx, float kx, float ky, int fill) {
        Shapes.shadow(ctx, kx - 5f, ky - 4.4f, 10f, 10f, 5f, 1.6f, 0x66000000);
        Shapes.circle(ctx, kx, ky, 5f, 0xFFFFFFFF);
        Shapes.circle(ctx, kx, ky, 3.4f, fill | 0xFF000000);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (hex.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (withChroma && chroma.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (swatchClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0 || mouseX < x - 4f || mouseX > x + width + 4f) {
            return false;
        }
        float svBottom = y + SV_HEIGHT;
        float hueTop = svBottom + GAP;
        float alphaTop = hueTop + BAR + GAP;
        if (mouseY >= y && mouseY <= svBottom) {
            drag = Drag.SV;
        } else if (mouseY >= hueTop - 4f && mouseY <= hueTop + BAR + 4f) {
            drag = Drag.HUE;
        } else if (mouseY >= alphaTop - 4f && mouseY <= alphaTop + BAR + 4f) {
            drag = Drag.ALPHA;
        } else {
            return false;
        }
        mouseDragged(mouseX, mouseY, button);
        return true;
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        float fx = clamp01((mouseX - x) / width);
        switch (drag) {
            case SV -> {
                hsv[1] = fx;
                hsv[2] = 1f - clamp01((mouseY - y) / SV_HEIGHT);
                push();
            }
            case HUE -> {
                hsv[0] = Math.min(fx, 0.9999f);
                push();
            }
            case ALPHA -> {
                alpha = Math.round(fx * 255f);
                push();
            }
            default -> hex.mouseDragged(mouseX, mouseY, button);
        }
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        drag = Drag.NONE;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        return hex.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        return hex.charTyped(input);
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(1f, v);
    }

    /** Small swatch of a color over a checkerboard, used in rows and buttons. */
    public static void swatch(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
        if (ColorUtil.alpha(color) < 255) {
            Shapes.checker(ctx, x, y, w, h, radius, 3f);
        }
        Shapes.rect(ctx, x, y, w, h, radius, color);
        Shapes.outline(ctx, x, y, w, h, radius, 1f, 0x1FFFFFFF);
    }
}
