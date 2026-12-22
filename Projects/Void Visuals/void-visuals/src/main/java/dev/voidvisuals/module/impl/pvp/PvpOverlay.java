package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;

/**
 * Every PvP look in one place: low fire and shield, clear water, hit and pop effects, carts, crystals,
 * crosshair and damage tint. One switch turns them all on or off; each part has its own switch and settings.
 */
public final class PvpOverlay extends Module {
    public PvpOverlay(Module... parts) {
        super("PvP Overlay", "Low fire and shield, carts, crystals, hits and more", Category.PVP);
        for (Module part : parts) {
            addPart(part);
        }
    }

    /** Also puts every part back to its default switch and settings. */
    @Override
    public void resetSettings() {
        super.resetSettings();
        for (Module part : parts()) {
            part.resetSettings();
            part.setEnabled(part.defaultEnabled());
        }
    }
}
