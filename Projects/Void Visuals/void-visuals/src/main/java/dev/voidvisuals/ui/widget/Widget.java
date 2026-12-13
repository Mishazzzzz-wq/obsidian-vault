package dev.voidvisuals.ui.widget;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;

/**
 * Base class of every UI element. Coordinates are floats in panel-local units; the screen converts
 * mouse positions into the same space (accounting for scroll offsets and the open animation)
 * before calling the input methods.
 */
public abstract class Widget {
    protected float x;
    protected float y;
    protected float width;
    protected float height;

    public void setBounds(float x, float y, float width, float height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }

    public float width() {
        return width;
    }

    public float height() {
        return height;
    }

    public boolean isMouseOver(float mouseX, float mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    public abstract void render(DrawContext ctx, float mouseX, float mouseY, float delta);

    /** @return true if the click was consumed. */
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        return false;
    }

    public void mouseReleased(float mouseX, float mouseY, int button) {
    }

    public void mouseDragged(float mouseX, float mouseY, int button) {
    }

    /** @return true if the scroll was consumed. */
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        return false;
    }

    /** Only called on the focused widget. @return true if the key was consumed. */
    public boolean keyPressed(KeyInput input) {
        return false;
    }

    /** Only called on the focused widget. */
    public boolean charTyped(CharInput input) {
        return false;
    }

    /** Called when another widget takes focus or the page closes. */
    public void onFocusLost() {
    }
}
