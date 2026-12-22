package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.world.World;

import java.util.List;

/**
 * Fog color and distance, optional per-dimension profiles, water/lava overrides and a depth-based
 * distance blur. Status-effect fog (blindness, darkness) and powder snow are never changed.
 */
public final class Atmosphere extends Module {
    private static final List<String> DIMS = List.of("Overworld", "Nether", "End");

    private final ModeSetting colorMode = addSetting(new ModeSetting("Fog Color", "Where the fog color comes from", "Match Sky",
            List.of("Vanilla", "Match Sky", "Custom")));
    private final ActionSetting preset = addSetting(new ActionSetting("Preset", "Load a ready-made fog look into the current profile",
            List.of("Dune Haze", "Pink Mist", "Teal Haze", "Snow Haze", "Default"), "Apply", this::applyPreset));
    private final BooleanSetting perDimension = addSetting(new BooleanSetting("Per Dimension", "Separate fog for Overworld, Nether and End", false));
    private final ModeSetting editing = addSetting(new ModeSetting("Edit Profile", "Which dimension's fog the rows below change", "Overworld", DIMS)
            .visibleWhen(perDimension::get));
    private final Profile[] profiles = {
            new Profile(0, "", 0xFFE6C98F, 75, 100, 1.0),
            new Profile(1, "Nether ", 0xFF6B3412, 20, 80, 1.0),
            new Profile(2, "End ", 0xFF2B2013, 40, 100, 1.0)
    };
    private final BooleanSetting noFog = addSetting(new BooleanSetting("No Fog", "Remove distance and weather fog (effects like blindness are kept)", false));
    private final BooleanSetting fogBlur = addSetting(new BooleanSetting("Fog Blur", "Blur the world with distance", false));
    private final NumberSetting blurStrength = addSetting(new NumberSetting("Blur Strength", "How blurry the distance gets", 0.7, 0.1, 1, 0.05)
            .visibleWhen(fogBlur::get));
    private final NumberSetting blurStart = addSetting(new NumberSetting("Blur Start", "Distance where blur begins", 24, 4, 160, 1)
            .suffix(" blocks").visibleWhen(fogBlur::get));
    private final BooleanSetting waterOverride = addSetting(new BooleanSetting("Water Override", "Custom underwater fog", false));
    private final ColorSetting waterColor = addSetting(new ColorSetting("Water Color", "Underwater fog color; alpha sets strength", 0xFF1F6FB2)
            .visibleWhen(waterOverride::get));
    private final NumberSetting waterDistance = addSetting(new NumberSetting("Water Distance", "How far you see underwater", 48, 8, 96, 1)
            .suffix(" blocks").visibleWhen(waterOverride::get));
    private final BooleanSetting lavaOverride = addSetting(new BooleanSetting("Lava Override", "Custom in-lava fog color and distance", false));
    private final ColorSetting lavaColor = addSetting(new ColorSetting("Lava Color", "In-lava fog color; alpha sets strength", 0xFFC2410C)
            .visibleWhen(lavaOverride::get));
    private final NumberSetting lavaDistance = addSetting(new NumberSetting("Lava Distance", "How far you see inside lava", 4, 1, 10, 0.5)
            .suffix(" blocks").visibleWhen(lavaOverride::get));

    public Atmosphere() {
        super("Atmosphere", "Fog color, distance, blur and per-dimension profiles", Category.VISUALS);
    }

    private final class Profile {
        final int index;
        final ColorSetting color;
        final NumberSetting start;
        final NumberSetting end;
        final NumberSetting density;

        Profile(int index, String prefix, int color, double start, double end, double density) {
            this.index = index;
            this.color = addSetting(new ColorSetting(prefix + "Fog Tint", "Custom fog color", color)
                    .visibleWhen(() -> shown(index) && colorMode.get().equals("Custom")));
            this.start = addSetting(new NumberSetting(prefix + "Fog Start", "Where fog begins, % of render distance", start, 0, 100, 1)
                    .suffix("%").visibleWhen(() -> shown(index)));
            this.end = addSetting(new NumberSetting(prefix + "Fog End", "Where fog is solid, % of render distance", end, 5, 100, 1)
                    .suffix("%").visibleWhen(() -> shown(index)));
            this.density = addSetting(new NumberSetting(prefix + "Density", "Fog thickness (0 = clear, 2 = heavy)", density, 0, 2, 0.05)
                    .visibleWhen(() -> shown(index)));
        }
    }

    private void applyPreset(int index) {
        Profile p = current();
        switch (index) {
            case 0 -> fog(p, "Custom", 0xFFE6C98F, 10, 80, 1.2);
            case 1 -> fog(p, "Custom", 0xFFF7D7E6, 0, 20, 2.0);
            case 2 -> fog(p, "Custom", 0xFF0B4446, 5, 60, 1.3);
            case 3 -> fog(p, "Custom", 0xFFE4ECF2, 0, 45, 1.5);
            default -> fog(p, "Match Sky", p.color.defaultValue(), 75, 100, 1.0);
        }
    }

    private void fog(Profile p, String mode, int color, double start, double end, double density) {
        colorMode.set(mode);
        noFog.set(false);
        p.color.set(color);
        p.start.set(start);
        p.end.set(end);
        p.density.set(density);
    }

    private boolean shown(int index) {
        return perDimension.get() ? editing.index() == index : index == 0;
    }

    private Profile current() {
        if (!perDimension.get()) {
            return profiles[0];
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return profiles[0];
        }
        if (client.world.getRegistryKey() == World.NETHER) {
            return profiles[1];
        }
        if (client.world.getRegistryKey() == World.END) {
            return profiles[2];
        }
        return profiles[0];
    }

    public boolean noFog() {
        return noFog.get();
    }

    /** Fog color mode: 0 vanilla, 1 match sky, 2 custom. */
    public int colorModeIndex() {
        return colorMode.index();
    }

    public int customColor() {
        return current().color.resolved();
    }

    public float startFraction() {
        return current().start.get().floatValue() / 100f;
    }

    public float endFraction() {
        return Math.max(current().end.get().floatValue(), current().start.get().floatValue() + 1f) / 100f;
    }

    public float density() {
        return current().density.get().floatValue();
    }

    public boolean waterOverride() {
        return waterOverride.get();
    }

    public int waterColor() {
        return waterColor.resolved();
    }

    public float waterDistance() {
        return waterDistance.get().floatValue();
    }

    public boolean lavaOverride() {
        return lavaOverride.get();
    }

    public int lavaColor() {
        return lavaColor.resolved();
    }

    public float lavaDistance() {
        return lavaDistance.get().floatValue();
    }

    public boolean fogBlurActive() {
        return isEnabled() && fogBlur.get();
    }

    public float fogBlurSpread() {
        return 1f + blurStrength.get().floatValue() * 2.5f;
    }

    /** Fog-blur pass parameters: P0 = start, end, max blend. */
    public void fillFogBlur(float[] p) {
        float start = blurStart.get().floatValue();
        float rd = MinecraftClient.getInstance().options.getClampedViewDistance() * 16f;
        p[0] = start;
        p[1] = Math.max(start + 8f, rd * 0.85f);
        p[2] = blurStrength.get().floatValue();
    }
}
