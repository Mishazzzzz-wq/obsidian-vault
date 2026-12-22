package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;

/** Grades only the sky (tint, saturation, brightness) and adds a soft bloom from its bright parts. */
public final class ShaderSkies extends Module {
    private final ColorSetting tint = addSetting(new ColorSetting("Tint", "Sky tint color", 0xFFFFD27A));
    private final NumberSetting tintAmount = addSetting(new NumberSetting("Tint Amount", "How strongly the tint applies", 0.35, 0, 1, 0.05));
    private final NumberSetting saturation = addSetting(new NumberSetting("Saturation", "Sky color saturation", 1.25, 0, 2, 0.05));
    private final NumberSetting brightness = addSetting(new NumberSetting("Brightness", "Sky brightness", 1.05, 0.5, 1.6, 0.05));
    private final NumberSetting bloom = addSetting(new NumberSetting("Bloom", "Glow strength from bright sky areas", 0.8, 0, 2, 0.05));
    private final NumberSetting threshold = addSetting(new NumberSetting("Bloom Threshold", "Brightness where glow starts", 0.6, 0.2, 0.95, 0.05));

    public ShaderSkies() {
        super("Shader Skies", "Sky-only tint, grading and bloom", Category.VISUALS);
    }

    /** Bright-pass parameters (sky pixels only). */
    public void fillThreshold(float[] p) {
        p[0] = threshold.get().floatValue();
        p[1] = 0.2f;
        p[2] = 1f;
    }

    /** Composite parameters: P0 tint + amount, P1 bloom, saturation, brightness. */
    public void fillComposite(float[] p) {
        int c = tint.resolved();
        p[0] = ColorUtil.red(c) / 255f;
        p[1] = ColorUtil.green(c) / 255f;
        p[2] = ColorUtil.blue(c) / 255f;
        p[3] = tintAmount.get().floatValue();
        p[4] = bloom.get().floatValue();
        p[5] = saturation.get().floatValue();
        p[6] = brightness.get().floatValue();
    }
}
