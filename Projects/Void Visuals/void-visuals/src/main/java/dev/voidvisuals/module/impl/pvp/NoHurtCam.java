package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.NumberSetting;

/**
 * Removes or weakens the screen tilt when you take damage (the same thing vanilla's Damage Tilt
 * accessibility option scales), and can drop the sideways roll while dying. Camera only.
 */
public final class NoHurtCam extends Module {
    private final NumberSetting strength = addSetting(new NumberSetting("Strength", "Hurt tilt left (0 = none, 100 = vanilla)", 0, 0, 100, 5)
            .suffix("%").zeroLabel("None"));
    private final BooleanSetting deathRoll = addSetting(new BooleanSetting("No Death Roll", "Keep the camera level while dying", false));

    public NoHurtCam() {
        super("No Hurt Cam", "Removes the screen shake when you take damage", Category.PVP);
    }

    /** Multiplier for vanilla's damage tilt; 1 when the module is off. */
    public double tiltScale() {
        return isEnabled() ? strength.get() / 100.0 : 1.0;
    }

    public boolean hideDeathRoll() {
        return isEnabled() && deathRoll.get();
    }
}
