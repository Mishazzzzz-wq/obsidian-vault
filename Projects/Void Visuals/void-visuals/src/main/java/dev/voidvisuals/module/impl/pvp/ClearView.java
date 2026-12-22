package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.NumberSetting;

/**
 * Pushes water and lava fog further out and can hide the underwater texture overlay. Only the
 * fog distance you see changes; blocks and entities behind walls are never revealed.
 */
public final class ClearView extends Module {
    private final BooleanSetting water = addSetting(new BooleanSetting("Clear Water", "Push underwater fog out", true));
    private final NumberSetting waterDistance = addSetting(new NumberSetting("Water Distance", "Underwater view distance", 96, 16, 256, 4)
            .suffix(" blocks").visibleWhen(water::get));
    private final BooleanSetting lava = addSetting(new BooleanSetting("Clear Lava", "See further while in lava", true));
    private final NumberSetting lavaDistance = addSetting(new NumberSetting("Lava Distance", "In-lava view distance", 12, 2, 32, 1)
            .suffix(" blocks").visibleWhen(lava::get));
    private final BooleanSetting noOverlay = addSetting(new BooleanSetting("No Water Overlay", "Hide the underwater texture", true));

    public ClearView() {
        super("Clear View", "Clearer view in water and lava", Category.PVP, true);
    }

    public boolean water() {
        return water.get();
    }

    public float waterDistance() {
        return waterDistance.get().floatValue();
    }

    public boolean lava() {
        return lava.get();
    }

    public float lavaDistance() {
        return lavaDistance.get().floatValue();
    }

    public boolean removeWaterOverlay() {
        return isEnabled() && noOverlay.get();
    }
}
