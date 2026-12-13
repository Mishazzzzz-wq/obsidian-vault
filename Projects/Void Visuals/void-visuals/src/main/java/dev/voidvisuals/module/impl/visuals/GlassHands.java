package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;

/** Draws your first-person arms as tinted glass with a bright rim. */
public final class GlassHands extends Module {
    private final NumberSetting opacity = addSetting(new NumberSetting("Opacity", "How solid the arm looks", 0.4, 0.05, 1, 0.05));
    private final ColorSetting tint = addSetting(new ColorSetting("Tint", "Glass color", 0xFFBFD9FF));
    private final NumberSetting rim = addSetting(new NumberSetting("Rim", "Edge highlight strength", 0.7, 0, 1, 0.05));

    public GlassHands() {
        super("Glass Hands", "See-through tinted first-person arms", Category.VISUALS);
    }

    /** Vertex color for the arm: tint RGB with the opacity as alpha. */
    public int color() {
        return ColorUtil.withAlpha(tint.resolved(), Math.round(opacity.get().floatValue() * 255f));
    }

    /** Rim strength packed into the overlay coordinate the glass shader reads. */
    public int rimOverlay() {
        return Math.round(rim.get().floatValue() * 1000f) & 0xFFFF;
    }
}
