package dev.voidvisuals.setting;

import com.google.gson.JsonElement;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * A single user-editable value owned by a module. Serialized with Gson.
 * Every real change notifies the owner (so modules can react) and the global change hook
 * (so config autosaves).
 */
public abstract class Setting<T> {
    /** Called after any setting anywhere changes. Installed by the mod core for autosave. */
    private static Runnable globalChangeHook = () -> { };

    private final String name;
    private final String description;
    private final T defaultValue;
    protected T value;
    private Runnable ownerListener;
    private BooleanSupplier visibility = () -> true;

    protected Setting(String name, String description, T defaultValue) {
        this.name = name;
        this.description = description;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public static void setGlobalChangeHook(Runnable hook) {
        globalChangeHook = hook;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public T get() {
        return value;
    }

    public T defaultValue() {
        return defaultValue;
    }

    public void set(T newValue) {
        if (Objects.equals(value, newValue)) {
            return;
        }
        value = newValue;
        notifyChanged();
    }

    /** Tells the owner and the autosave hook that this setting changed. */
    protected final void notifyChanged() {
        if (ownerListener != null) {
            ownerListener.run();
        }
        globalChangeHook.run();
    }

    /** Transient settings (buttons, presets) are never written to config files or share codes. */
    public boolean isTransient() {
        return false;
    }

    public void reset() {
        set(defaultValue);
    }

    /** Hides the row in the settings page unless the condition holds (e.g. only in "Custom" mode). */
    @SuppressWarnings("unchecked")
    public <S extends Setting<T>> S visibleWhen(BooleanSupplier condition) {
        this.visibility = condition;
        return (S) this;
    }

    public boolean isVisible() {
        return visibility.getAsBoolean();
    }

    public void setOwnerListener(Runnable listener) {
        this.ownerListener = listener;
    }

    /** Serialize this setting's current value. */
    public abstract JsonElement toJson();

    /** Read the value back from JSON. Invalid input leaves the current value untouched. */
    public abstract void fromJson(JsonElement json);
}
