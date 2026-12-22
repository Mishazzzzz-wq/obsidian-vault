package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.NumberSetting;

/** Lowers and fades the first-person fire overlay so burning doesn't hide the screen. */
public final class LowFire extends Module {
    private final NumberSetting height = addSetting(new NumberSetting("Height", "How far to lower the flames", 0.25, 0, 0.5, 0.01));
    private final NumberSetting opacity = addSetting(new NumberSetting("Opacity", "Flame opacity", 0.6, 0.1, 1, 0.05));

    public LowFire() {
        super("Low Fire", "Lower, fainter first-person fire overlay", Category.PVP, true);
    }

    /** The overlay's vertical offset (vanilla -0.3) after lowering. */
    public float offsetY(float vanilla) {
        return vanilla - height.get().floatValue();
    }

    public float alpha(float vanilla) {
        return vanilla * opacity.get().floatValue();
    }
}
