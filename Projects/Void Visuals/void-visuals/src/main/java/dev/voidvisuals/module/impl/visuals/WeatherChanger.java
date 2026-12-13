package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;

import java.util.List;

/** Shows clear skies, rain, snow or a thunderstorm on your screen only, with a precipitation tint. */
public final class WeatherChanger extends Module {
    private final ModeSetting weather = addSetting(new ModeSetting("Weather", "Weather to show", "Clear", List.of("Clear", "Rain", "Snow", "Thunder")));
    private final NumberSetting intensity = addSetting(new NumberSetting("Intensity", "How heavy the weather looks", 1, 0.1, 1, 0.05)
            .visibleWhen(() -> !weather.get().equals("Clear")));
    private final BooleanSetting tint = addSetting(new BooleanSetting("Tint", "Color the rain or snow", false));
    private final ColorSetting tintColor = addSetting(new ColorSetting("Tint Color", "Precipitation color", 0xFF9FC3FF).visibleWhen(tint::get));
    private float rain;
    private float prevRain;
    private float thunder;
    private float prevThunder;

    public WeatherChanger() {
        super("Weather Changer", "Visual clear / rain / snow / thunder with tint", Category.VISUALS);
    }

    @Override
    public void onTick() {
        prevRain = rain;
        prevThunder = thunder;
        boolean wet = !weather.get().equals("Clear");
        float targetRain = wet ? intensity.get().floatValue() : 0f;
        float targetThunder = weather.get().equals("Thunder") ? intensity.get().floatValue() : 0f;
        rain = approach(rain, targetRain, 0.04f);
        thunder = approach(thunder, targetThunder, 0.04f);
    }

    private static float approach(float value, float target, float step) {
        return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
    }

    public float rainGradient(float delta) {
        return MathHelper.lerp(delta, prevRain, rain);
    }

    public float thunderGradient(float delta) {
        return MathHelper.lerp(delta, prevThunder, thunder);
    }

    public Biome.Precipitation precipitation(Biome.Precipitation vanilla) {
        return switch (weather.get()) {
            case "Snow" -> Biome.Precipitation.SNOW;
            case "Rain", "Thunder" -> Biome.Precipitation.RAIN;
            default -> vanilla;
        };
    }

    /** Recolors a precipitation vertex color (white with alpha) when tinting is on. */
    public int tint(int vanilla) {
        if (!tint.get()) {
            return vanilla;
        }
        return ColorUtil.withAlpha(tintColor.resolved(), ColorUtil.alpha(vanilla));
    }
}
