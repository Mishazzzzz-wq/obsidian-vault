package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;

import java.util.List;

/** Soft, washed-out grade: desaturation, lifted blacks, whiter fog, cool/warm tint and a vignette. */
public final class Pale extends Module {
    private final NumberSetting desaturation = addSetting(new NumberSetting("Desaturation", "Remove color", 0.55, 0, 1, 0.05));
    private final NumberSetting whiteLift = addSetting(new NumberSetting("White Lift", "Raise dark areas toward white", 0.12, 0, 0.5, 0.01));
    private final NumberSetting fogWhiteness = addSetting(new NumberSetting("Fog Whiteness", "Push fog toward white", 0.5, 0, 1, 0.05));
    private final ModeSetting tint = addSetting(new ModeSetting("Tint", "Color temperature", "Cool", List.of("Cool", "Neutral", "Warm")));
    private final NumberSetting tintStrength = addSetting(new NumberSetting("Tint Strength", "How strong the tint is", 0.3, 0, 1, 0.05)
            .visibleWhen(() -> !tint.get().equals("Neutral")));
    private final NumberSetting vignette = addSetting(new NumberSetting("Vignette", "Darken screen edges", 0.25, 0, 1, 0.05));
    private final BooleanSetting keepUi = addSetting(new BooleanSetting("Keep UI Unaffected", "Grade only the world, not the HUD and menus", true));

    public Pale() {
        super("Pale", "Washed, misty color grade (not with Vibrant)", Category.VISUALS);
    }

    @Override
    protected void onEnable() {
        Modules.VIBRANT.setEnabled(false);
    }

    public boolean keepUi() {
        return keepUi.get();
    }

    public float fogWhiteness() {
        return fogWhiteness.get().floatValue();
    }

    public void fillGrade(float[] p) {
        p[0] = 1f - desaturation.get().floatValue();
        p[7] = whiteLift.get().floatValue();
        switch (tint.get()) {
            case "Cool" -> {
                p[8] = 0.72f;
                p[9] = 0.84f;
                p[10] = 1f;
                p[11] = tintStrength.get().floatValue();
            }
            case "Warm" -> {
                p[8] = 1f;
                p[9] = 0.86f;
                p[10] = 0.7f;
                p[11] = tintStrength.get().floatValue();
            }
            default -> p[11] = 0f;
        }
        p[12] = vignette.get().floatValue();
        p[13] = 0.45f;
        p[14] = 0.6f;
        p[16] = 0.06f;
        p[17] = 0.07f;
        p[18] = 0.09f;
    }
}
