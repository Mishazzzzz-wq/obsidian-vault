package dev.voidvisuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * A button row instead of a stored value: "Apply" a chosen preset, "Undo", and so on.
 * With several options the row shows a cycler next to the button; the value is the selected
 * option's index. Never persisted.
 */
public final class ActionSetting extends Setting<Integer> {
    private final Supplier<List<String>> options;
    private final String buttonLabel;
    private final IntConsumer action;

    /** A single button. */
    public ActionSetting(String name, String description, String buttonLabel, Runnable action) {
        this(name, description, List.of(), buttonLabel, index -> action.run());
    }

    /** A cycler of options plus a button that runs {@code action} with the selected index. */
    public ActionSetting(String name, String description, List<String> options, String buttonLabel, IntConsumer action) {
        this(name, description, () -> options, buttonLabel, action);
    }

    /** The same with options that can change, such as the files in a folder. They are read again on every use. */
    public ActionSetting(String name, String description, Supplier<List<String>> options, String buttonLabel, IntConsumer action) {
        super(name, description, 0);
        this.options = options;
        this.buttonLabel = buttonLabel;
        this.action = action;
    }

    public List<String> options() {
        return options.get();
    }

    public String buttonLabel() {
        return buttonLabel;
    }

    public void run() {
        action.accept(get());
    }

    @Override
    public void set(Integer newValue) {
        List<String> options = options();
        if (options.isEmpty()) {
            super.set(0);
        } else {
            super.set(Math.floorMod(newValue, options.size()));
        }
    }

    @Override
    public boolean isTransient() {
        return true;
    }

    @Override
    public JsonElement toJson() {
        return JsonNull.INSTANCE;
    }

    @Override
    public void fromJson(JsonElement json) {
        // Nothing stored.
    }
}
