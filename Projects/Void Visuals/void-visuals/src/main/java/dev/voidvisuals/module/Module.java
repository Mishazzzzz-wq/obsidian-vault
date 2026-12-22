package dev.voidvisuals.module;

import dev.voidvisuals.setting.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Base class for every toggleable feature. Subclasses register their settings in the
 * constructor with {@link #addSetting(Setting)} and react to enable/disable transitions.
 * Render and tick hooks check {@link #isEnabled()} first, so disabled modules do no work.
 */
public abstract class Module {
    /** Called whenever any module is toggled. Installed by the mod core for autosave. */
    private static Runnable toggleHook = () -> { };
    private static final List<java.util.function.Consumer<Module>> TOGGLE_LISTENERS = new ArrayList<>();

    private final String name;
    private final String description;
    private final Category category;
    private final boolean defaultEnabled;
    private final List<Setting<?>> settings = new ArrayList<>();
    private final List<Module> parts = new ArrayList<>();
    private Module parent;
    private boolean enabled;

    protected Module(String name, String description, Category category) {
        this(name, description, category, false);
    }

    protected Module(String name, String description, Category category, boolean defaultEnabled) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.defaultEnabled = defaultEnabled;
        this.enabled = defaultEnabled;
    }

    public static void setToggleHook(Runnable hook) {
        toggleHook = hook;
    }

    /** Called with the module after every real on/off change (for HUD feedback). */
    public static void addToggleListener(java.util.function.Consumer<Module> listener) {
        TOGGLE_LISTENERS.add(listener);
    }

    public final String name() {
        return name;
    }

    public final String description() {
        return description;
    }

    public final Category category() {
        return category;
    }

    /** Whether the module does its work: switched on, and so is the module it is part of. */
    public final boolean isEnabled() {
        return enabled && (parent == null || parent.isEnabled());
    }

    /** The module's own switch. A part can be switched on while the module it belongs to is off. */
    public final boolean isSwitchedOn() {
        return enabled;
    }

    /** The module this one is a part of, or null. Parts are shown inside it, not in the module lists. */
    public final Module parent() {
        return parent;
    }

    public final List<Module> parts() {
        return Collections.unmodifiableList(parts);
    }

    protected final void addPart(Module part) {
        part.parent = this;
        parts.add(part);
    }

    /** Turns the module on together with the module it is part of. */
    public final void turnOn() {
        if (parent != null) {
            parent.turnOn();
        }
        setEnabled(true);
    }

    /** Turns the module on or off, calling the matching lifecycle hook once per real change. */
    public final void setEnabled(boolean value) {
        if (this.enabled == value) {
            return;
        }
        this.enabled = value;
        if (parent == null || parent.isEnabled()) {
            applyState();
        }
        toggleHook.run();
        for (java.util.function.Consumer<Module> l : TOGGLE_LISTENERS) {
            l.accept(this);
        }
    }

    /** Calls the lifecycle hook for the new state, here and in every part that is switched on. */
    private void applyState() {
        if (isEnabled()) {
            onEnable();
        } else {
            onDisable();
        }
        for (Module part : parts) {
            if (part.enabled) {
                part.applyState();
            }
        }
    }

    public final void toggle() {
        setEnabled(!enabled);
    }

    protected final <S extends Setting<?>> S addSetting(S setting) {
        settings.add(setting);
        setting.setOwnerListener(() -> onSettingChanged(setting));
        return setting;
    }

    public final List<Setting<?>> settings() {
        return Collections.unmodifiableList(settings);
    }

    /** Restores every setting (not the enabled flag) to its default. */
    public void resetSettings() {
        for (Setting<?> s : settings) {
            s.reset();
        }
    }

    public boolean defaultEnabled() {
        return defaultEnabled;
    }

    /** Called once when the module switches on. */
    protected void onEnable() {
    }

    /** Called once when the module switches off. Release any state here. */
    protected void onDisable() {
    }

    /** Called every client tick while the module is enabled and a world is loaded. */
    public void onTick() {
    }

    /** Called for every key press while no screen is open, only while the module is enabled. */
    public void onKeyPressed(int key) {
    }

    /** Called after one of this module's settings changed value. */
    protected void onSettingChanged(Setting<?> setting) {
    }

    /** Called after a config snapshot was applied to this module. */
    public void onSettingsLoaded() {
    }
}
