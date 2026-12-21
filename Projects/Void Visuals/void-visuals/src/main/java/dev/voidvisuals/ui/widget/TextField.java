package dev.voidvisuals.ui.widget;

import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.Animation;
import dev.voidvisuals.ui.anim.Easing;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;
import java.util.function.IntPredicate;

/**
 * Single-line text input drawn as a pill: placeholder, blinking caret, selection, clipboard
 * (Ctrl+A/C/X/V), Home/End, word-free arrow navigation and horizontal scrolling for long text.
 */
public class TextField extends Widget {
    private static final FontStyle FONT = FontStyle.SMALL_MEDIUM;
    private static final float PAD = 9f;

    private final UiHost host;
    private final String placeholder;
    private final int maxLength;
    private IntPredicate filter = c -> c >= 32 && c != 127;
    private Consumer<String> onChange = s -> { };
    private Consumer<String> onSubmit = s -> { };
    private String text = "";
    private int cursor;
    private int anchor = -1;
    private float scrollX;
    private long lastEdit;
    private float leftInset;
    private boolean pill = true;
    private final Animation focusAnim = new Animation(0f, 140f, Easing.EASE_OUT_CUBIC);
    private final Animation hoverAnim = new Animation(0f, 120f, Easing.EASE_OUT_QUAD);

    public TextField(UiHost host, String placeholder, int maxLength) {
        this.host = host;
        this.placeholder = placeholder;
        this.maxLength = maxLength;
    }

    public TextField filter(IntPredicate filter) {
        this.filter = filter;
        return this;
    }

    public TextField onChange(Consumer<String> listener) {
        this.onChange = listener;
        return this;
    }

    public TextField onSubmit(Consumer<String> listener) {
        this.onSubmit = listener;
        return this;
    }

    /** Space reserved on the left (for a search icon). */
    public TextField leftInset(float inset) {
        this.leftInset = inset;
        return this;
    }

    /** When false the field draws no background of its own. */
    public TextField pill(boolean pill) {
        this.pill = pill;
        return this;
    }

    public String text() {
        return text;
    }

    /** Replaces the text without firing the change listener. */
    public void setText(String value) {
        text = value.length() > maxLength ? value.substring(0, maxLength) : value;
        cursor = text.length();
        anchor = -1;
    }

    public boolean isFocused() {
        return host.isFocused(this);
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        boolean focused = isFocused();
        focusAnim.animateTo(focused ? 1f : 0f);
        hoverAnim.animateTo(isMouseOver(mouseX, mouseY) ? 1f : 0f);
        float f = focusAnim.get();
        if (pill) {
            int bg = ColorUtil.lerp(Theme.CONTROL, Theme.CONTROL_HOVER, Math.max(hoverAnim.get() * 0.7f, f));
            Shapes.rect(ctx, x, y, width, height, Theme.PILL_RADIUS, bg);
            int border = ColorUtil.lerp(Theme.CONTROL_BORDER, ColorUtil.withAlpha(Theme.accent(), 0xB0), f);
            Shapes.outline(ctx, x, y, width, height, Theme.PILL_RADIUS, 1f, border);
        }

        float textLeft = x + PAD + leftInset;
        float textRight = x + width - PAD;
        float visible = Math.max(1f, textRight - textLeft);
        float baseline = TextDraw.centerBaseline(FONT, y + height * 0.5f);
        float caretX = TextDraw.width(text.substring(0, cursor), FONT);
        if (caretX - scrollX > visible) {
            scrollX = caretX - visible;
        } else if (caretX < scrollX) {
            scrollX = caretX;
        }
        float maxScroll = Math.max(0f, TextDraw.width(text, FONT) - visible);
        scrollX = Math.max(0f, Math.min(scrollX, maxScroll));

        ctx.enableScissor((int) Math.floor(textLeft - 1), (int) Math.floor(y), (int) Math.ceil(textRight + 1), (int) Math.ceil(y + height));
        if (text.isEmpty()) {
            TextDraw.draw(ctx, placeholder, FONT, textLeft, baseline, Theme.SUBTEXT);
        } else {
            if (anchor >= 0 && anchor != cursor && focused) {
                int a = Math.min(anchor, cursor);
                int b = Math.max(anchor, cursor);
                float sx = textLeft + TextDraw.width(text.substring(0, a), FONT) - scrollX;
                float ex = textLeft + TextDraw.width(text.substring(0, b), FONT) - scrollX;
                Shapes.rect(ctx, sx, y + height * 0.22f, ex - sx, height * 0.56f, 1.5f, ColorUtil.withAlpha(Theme.accent(), 0x66));
            }
            TextDraw.draw(ctx, text, FONT, textLeft - scrollX, baseline, Theme.TEXT);
        }
        if (focused) {
            boolean blinkOn = (UiClock.nowMs() - lastEdit) < 500 || (UiClock.nowMs() / 530L) % 2L == 0L;
            if (blinkOn) {
                float cx = textLeft + caretX - scrollX;
                Shapes.rect(ctx, cx, y + height * 0.24f, 1f, height * 0.52f, 0.5f, Theme.accent());
            }
        }
        ctx.disableScissor();
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (!isMouseOver(mouseX, mouseY)) {
            if (isFocused()) {
                host.releaseFocus(this);
            }
            return false;
        }
        host.requestFocus(this);
        float local = mouseX - (x + PAD + leftInset) + scrollX;
        cursor = indexAt(local);
        anchor = -1;
        lastEdit = UiClock.nowMs();
        return true;
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        if (!isFocused()) {
            return;
        }
        int index = indexAt(mouseX - (x + PAD + leftInset) + scrollX);
        if (anchor < 0) {
            anchor = cursor;
        }
        cursor = index;
    }

    private int indexAt(float localX) {
        float prev = 0f;
        for (int i = 1; i <= text.length(); i++) {
            float w = TextDraw.width(text.substring(0, i), FONT);
            if (localX < (prev + w) * 0.5f) {
                return i - 1;
            }
            prev = w;
        }
        return text.length();
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        lastEdit = UiClock.nowMs();
        if (input.isEscape()) {
            host.releaseFocus(this);
            return true;
        }
        if (input.isEnter()) {
            onSubmit.accept(text);
            return true;
        }
        if (input.isSelectAll()) {
            anchor = 0;
            cursor = text.length();
            return true;
        }
        if (input.isCopy()) {
            if (hasSelection()) {
                MinecraftClient.getInstance().keyboard.setClipboard(selected());
            }
            return true;
        }
        if (input.isCut()) {
            if (hasSelection()) {
                MinecraftClient.getInstance().keyboard.setClipboard(selected());
                deleteSelection();
                changed();
            }
            return true;
        }
        if (input.isPaste()) {
            insert(MinecraftClient.getInstance().keyboard.getClipboard());
            return true;
        }
        boolean shift = input.hasShift();
        switch (input.key()) {
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (hasSelection()) {
                    deleteSelection();
                } else if (cursor > 0) {
                    text = text.substring(0, cursor - 1) + text.substring(cursor);
                    cursor--;
                }
                changed();
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (hasSelection()) {
                    deleteSelection();
                } else if (cursor < text.length()) {
                    text = text.substring(0, cursor) + text.substring(cursor + 1);
                }
                changed();
                return true;
            }
            case GLFW.GLFW_KEY_LEFT -> {
                moveCursor(hasSelection() && !shift ? Math.min(anchor, cursor) : Math.max(0, cursor - 1), shift);
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                moveCursor(hasSelection() && !shift ? Math.max(anchor, cursor) : Math.min(text.length(), cursor + 1), shift);
                return true;
            }
            case GLFW.GLFW_KEY_HOME -> {
                moveCursor(0, shift);
                return true;
            }
            case GLFW.GLFW_KEY_END -> {
                moveCursor(text.length(), shift);
                return true;
            }
            default -> {
                // Other keys (letters) arrive through charTyped. Swallow them so they don't trigger
                // menu shortcuts while typing.
                return input.key() != GLFW.GLFW_KEY_TAB;
            }
        }
    }

    private void moveCursor(int to, boolean extend) {
        if (extend) {
            if (anchor < 0) {
                anchor = cursor;
            }
        } else {
            anchor = -1;
        }
        cursor = to;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!input.isValidChar() || !filter.test(input.codepoint())) {
            return true;
        }
        insert(input.asString());
        return true;
    }

    private void insert(String value) {
        StringBuilder clean = new StringBuilder();
        value.codePoints().filter(filter).forEach(clean::appendCodePoint);
        if (hasSelection()) {
            deleteSelection();
        }
        int room = maxLength - text.length();
        if (room <= 0 || clean.isEmpty()) {
            return;
        }
        String add = clean.length() > room ? clean.substring(0, room) : clean.toString();
        text = text.substring(0, cursor) + add + text.substring(cursor);
        cursor += add.length();
        lastEdit = UiClock.nowMs();
        changed();
    }

    private boolean hasSelection() {
        return anchor >= 0 && anchor != cursor;
    }

    private String selected() {
        return text.substring(Math.min(anchor, cursor), Math.max(anchor, cursor));
    }

    private void deleteSelection() {
        int a = Math.min(anchor, cursor);
        int b = Math.max(anchor, cursor);
        text = text.substring(0, a) + text.substring(b);
        cursor = a;
        anchor = -1;
    }

    private void changed() {
        onChange.accept(text);
    }

    @Override
    public void onFocusLost() {
        anchor = -1;
    }
}
