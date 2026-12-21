package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * "Key: V" button. Click to listen, then press a key to bind it. Escape cancels; Backspace or
 * Delete clears the binding.
 */
public final class KeybindButton extends Widget {
    public static final float HEIGHT = 20f;
    private static final FontStyle FONT = FontStyle.SMALL_MEDIUM;

    private final UiHost host;
    private final IntSupplier getter;
    private final IntConsumer setter;
    private final Animation hover = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);
    private final Animation listen = new Animation(0f, 150f, Easing.EASE_OUT_CUBIC);

    public KeybindButton(UiHost host, IntSupplier getter, IntConsumer setter) {
        this.host = host;
        this.getter = getter;
        this.setter = setter;
    }

    public static String keyName(int key) {
        if (key == KeybindSetting.UNBOUND) {
            return "None";
        }
        String name = InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString();
        return name.length() > 14 ? name.substring(0, 14) : name;
    }

    private boolean listening() {
        return host.isFocused(this);
    }

    private String label() {
        return listening() ? "Press a key…" : "Key: " + keyName(getter.getAsInt());
    }

    public float preferredWidth() {
        return Math.max(64f, TextDraw.width(label(), FONT) + 20f);
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        hover.animateTo(isMouseOver(mouseX, mouseY) ? 1f : 0f);
        listen.animateTo(listening() ? 1f : 0f);
        float l = listen.get();
        int bg = ColorUtil.lerp(Theme.CONTROL, Theme.CONTROL_HOVER, hover.get());
        Shapes.rect(ctx, x, y, width, height, 7f, bg);
        float pulse = 0.55f + 0.45f * (float) Math.sin(UiClock.nowSeconds() * 6.0);
        int border = ColorUtil.lerp(Theme.CONTROL_BORDER, ColorUtil.withAlpha(Theme.accent(), (int) (0xC0 * pulse)), l);
        Shapes.outline(ctx, x, y, width, height, 7f, 1f, border);
        int text = ColorUtil.lerp(0xFFD8D8DE, Theme.accent(), l);
        String s = TextDraw.ellipsize(label(), FONT, width - 10f);
        TextDraw.drawCentered(ctx, s, FONT, x + width * 0.5f, TextDraw.centerBaseline(FONT, y + height * 0.5f), text);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!isMouseOver(mouseX, mouseY)) {
            if (listening()) {
                host.releaseFocus(this);
            }
            return false;
        }
        if (button == 0) {
            if (listening()) {
                host.releaseFocus(this);
            } else {
                host.requestFocus(this);
            }
            return true;
        }
        if (button == 1) {
            setter.accept(KeybindSetting.UNBOUND);
            host.releaseFocus(this);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (input.isEscape()) {
            host.releaseFocus(this);
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
            setter.accept(KeybindSetting.UNBOUND);
        } else if (key != GLFW.GLFW_KEY_UNKNOWN) {
            setter.accept(key);
        }
        host.releaseFocus(this);
        return true;
    }
}
