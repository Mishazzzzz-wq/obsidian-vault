package dev.voidvisuals.ui.widget;

/**
 * What a widget may ask of the screen hosting it: keyboard focus (one widget at a time) and short
 * status messages ("Copied code").
 */
public interface UiHost {
    void requestFocus(Widget widget);

    void releaseFocus(Widget widget);

    boolean isFocused(Widget widget);

    void toast(String message, boolean error);
}
