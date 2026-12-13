package dev.voidvisuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A bounded, stepped numeric value. Values are snapped to {@code step} and clamped to [min, max]. */
public final class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double step;
    private String zeroLabel;
    private String suffix = "";

    public NumberSetting(String name, String description, double defaultValue, double min, double max, double step) {
        super(name, description, clampStep(defaultValue, min, max, step));
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public double min() {
        return min;
    }

    public double max() {
        return max;
    }

    public double step() {
        return step;
    }

    /** Text shown instead of the number when the value is 0 (e.g. "Auto"). */
    public NumberSetting zeroLabel(String label) {
        this.zeroLabel = label;
        return this;
    }

    public String zeroLabel() {
        return zeroLabel;
    }

    /** Unit appended to the displayed value (e.g. "x", "°", " blocks"). */
    public NumberSetting suffix(String unit) {
        this.suffix = unit;
        return this;
    }

    public String suffix() {
        return suffix;
    }

    @Override
    public void set(Double newValue) {
        super.set(clampStep(newValue, min, max, step));
    }

    /** Normalized position in [0, 1] for slider rendering. */
    public float fraction() {
        return (float) ((get() - min) / (max - min));
    }

    public void setFraction(float fraction) {
        set(min + Math.max(0f, Math.min(1f, fraction)) * (max - min));
    }

    private static double clampStep(double v, double min, double max, double step) {
        double clamped = Math.max(min, Math.min(max, v));
        if (step <= 0) {
            return clamped;
        }
        double snapped = Math.round((clamped - min) / step) * step + min;
        // Remove binary floating point noise (0.6000000000000001) so saved values stay tidy.
        snapped = Math.round(snapped * 1_000_000d) / 1_000_000d;
        return Math.max(min, Math.min(max, snapped));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            set(json.getAsDouble());
        }
    }
}
