package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.NumberSetting;

/** Punchy color grade: saturation, contrast, brightness, bloom and per-channel boosts. */
public final class Vibrant extends Module {
    private final NumberSetting saturation = addSetting(new NumberSetting("Saturation", "Color intensity", 1.6, 1, 5, 0.05).suffix("x"));
    private final NumberSetting contrast = addSetting(new NumberSetting("Contrast", "Difference between darks and lights", 1.08, 0.5, 2, 0.01));
    private final NumberSetting brightness = addSetting(new NumberSetting("Brightness", "Overall brightness", 1.0, 0.5, 2, 0.01));
    private final NumberSetting bloom = addSetting(new NumberSetting("Bloom", "Glow around bright areas", 0.35, 0, 2, 0.05));
    private final NumberSetting red = addSetting(new NumberSetting("Red", "Red channel boost", 1, 0.5, 2, 0.01));
    private final NumberSetting green = addSetting(new NumberSetting("Green", "Green channel boost", 1, 0.5, 2, 0.01));
    private final NumberSetting blue = addSetting(new NumberSetting("Blue", "Blue channel boost", 1, 0.5, 2, 0.01));
    private final BooleanSetting keepUi = addSetting(new BooleanSetting("Keep UI Unaffected", "Grade only the world, not the HUD and menus", true));

    public Vibrant() {
        super("Vibrant", "Saturated, contrasty color grade (not with Pale)", Category.VISUALS);
    }

    @Override
    protected void onEnable() {
        Modules.PALE.setEnabled(false);
    }

    public boolean keepUi() {
        return keepUi.get();
    }

    public float bloom() {
        return bloom.get().floatValue();
    }

    public void fillGrade(float[] p) {
        p[0] = saturation.get().floatValue();
        p[1] = contrast.get().floatValue();
        p[2] = brightness.get().floatValue();
        p[4] = red.get().floatValue();
        p[5] = green.get().floatValue();
        p[6] = blue.get().floatValue();
    }
}
