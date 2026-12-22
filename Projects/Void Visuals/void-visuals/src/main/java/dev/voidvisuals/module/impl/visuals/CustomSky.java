package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.compat.Compat;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.sky.SkyState;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/**
 * Replaces the overworld sky with a procedural shader sky (gradient, aurora, galaxy, void or storm), with
 * optional custom stars, cloud color/height and fog that blends into the horizon.
 */
public final class CustomSky extends Module {
    /** Sand-colored clouds, set by the Dune looks and taken away again by the others. */
    private static final int DUNE_CLOUDS = 0x99F3DCA6;
    private static final List<String> MODES = List.of("Gradient", "Aurora", "Galaxy", "Void", "Storm");

    private final ModeSetting mode = addSetting(new ModeSetting("Mode", "Sky style", "Aurora", MODES));
    private final ActionSetting preset = addSetting(new ActionSetting("Preset", "Load a ready-made look",
            List.of("Dune", "Dune Night", "Sandstorm", "Galaxy", "Sunset", "Blood Moon", "Ocean", "Pale",
                    "Teal Storm", "Gold Storm", "Violet Storm", "Grey Smoke", "Dusk", "Snowfall", "Pink Mist"), "Apply", this::applyPreset));
    private final ColorSetting zenith = addSetting(new ColorSetting("Zenith", "Color straight overhead", 0xFFA8793F));
    private final ColorSetting horizon = addSetting(new ColorSetting("Horizon", "Color at the horizon", 0xFFF0D090));
    private final ColorSetting sunset = addSetting(new ColorSetting("Sunset", "Glow around a low sun", 0xFFFF9A3C));
    private final NumberSetting sunsetStrength = addSetting(new NumberSetting("Sunset Strength", "How strong the sunset glow is", 0.8, 0, 1, 0.05));
    private final ColorSetting accentA = addSetting(new ColorSetting("Accent A", "Aurora / nebula color one", 0xFFFFC861)
            .visibleWhen(() -> !mode.get().equals("Gradient")));
    private final ColorSetting accentB = addSetting(new ColorSetting("Accent B", "Aurora / nebula color two", 0xFFFF7A2E)
            .visibleWhen(() -> !mode.get().equals("Gradient")));
    private final NumberSetting accentIntensity = addSetting(new NumberSetting("Accent Intensity", "Brightness of the aurora or nebula", 1.0, 0, 2, 0.05)
            .visibleWhen(() -> !mode.get().equals("Gradient")));
    private final NumberSetting auroraSpeed = addSetting(new NumberSetting("Aurora Speed", "How fast the aurora or storm drifts", 1.0, 0, 4, 0.1)
            .suffix("x").visibleWhen(() -> mode.get().equals("Aurora") || mode.get().equals("Storm")));
    private final BooleanSetting stars = addSetting(new BooleanSetting("Stars", "Draw shader stars", true));
    private final NumberSetting starAmount = addSetting(new NumberSetting("Star Amount", "How many stars", 0.12, 0.02, 0.35, 0.01)
            .visibleWhen(stars::get));
    private final NumberSetting starBrightness = addSetting(new NumberSetting("Star Brightness", "Star intensity", 1.0, 0, 2, 0.05)
            .visibleWhen(stars::get));
    private final ColorSetting starColor = addSetting(new ColorSetting("Star Color", "Star tint", 0xFFFFEFCB).visibleWhen(stars::get));
    private final NumberSetting twinkle = addSetting(new NumberSetting("Twinkle", "Star flicker amount", 0.5, 0, 1, 0.05).visibleWhen(stars::get));
    private final BooleanSetting sun = addSetting(new BooleanSetting("Sun", "Show the sun", true));
    private final BooleanSetting moon = addSetting(new BooleanSetting("Moon", "Show the moon", true));
    private final BooleanSetting clouds = addSetting(new BooleanSetting("Clouds", "Show clouds", true));
    private final ColorSetting cloudColor = addSetting(new ColorSetting("Cloud Color", "Cloud tint; alpha sets how strongly it applies", DUNE_CLOUDS)
            .visibleWhen(clouds::get));
    private final NumberSetting cloudHeight = addSetting(new NumberSetting("Cloud Height", "Cloud layer Y level", 0, 0, 400, 1)
            .zeroLabel("Vanilla").visibleWhen(clouds::get));
    private final BooleanSetting blendFog = addSetting(new BooleanSetting("Blend Fog", "Fade terrain into the horizon color", true));

    public CustomSky() {
        super("Custom Sky", "Shader sky with aurora, galaxy, void and storm styles", Category.VISUALS);
    }

    /** True when the custom sky should be drawn instead of vanilla's. */
    public boolean replacesSky() {
        return isEnabled() && !Compat.shaderPackActive();
    }

    public boolean hideSun() {
        return replacesSky() && !sun.get();
    }

    public boolean hideMoon() {
        return replacesSky() && !moon.get();
    }

    public boolean drawsOwnStars() {
        return replacesSky();
    }

    public boolean hideClouds() {
        return replacesSky() && !clouds.get();
    }

    public int cloudColor(int vanilla) {
        if (!replacesSky()) {
            return vanilla;
        }
        int c = cloudColor.resolved();
        float k = ColorUtil.alpha(c) / 255f;
        return ColorUtil.withAlpha(ColorUtil.lerp(vanilla, c | 0xFF000000, k), ColorUtil.alpha(vanilla));
    }

    public float cloudHeight(float vanilla) {
        return replacesSky() && cloudHeight.get() > 0 ? cloudHeight.get().floatValue() : vanilla;
    }

    public boolean blendsFog() {
        return replacesSky() && blendFog.get();
    }

    private float daylight() {
        return MathHelper.clamp((SkyState.sunY() + 0.15f) / 0.4f, 0f, 1f);
    }

    /** The horizon color as the shader shows it right now (night-dimmed, rain-greyed). */
    public int fogColor() {
        int h = horizon.resolved();
        float r = ColorUtil.red(h) / 255f;
        float g = ColorUtil.green(h) / 255f;
        float b = ColorUtil.blue(h) / 255f;
        if (mode.index() <= 1) { // gradient and aurora follow the day; galaxy, void and storm don't
            float dim = 0.12f + 0.88f * daylight();
            r *= dim;
            g *= dim;
            b *= dim;
        }
        float rain = 1f - SkyState.clearness;
        float l = (0.2126f * r + 0.7152f * g + 0.0722f * b) * 0.6f;
        r += (l - r) * rain * 0.6f;
        g += (l - g) * rain * 0.6f;
        b += (l - b) * rain * 0.6f;
        return ColorUtil.argbF(1f, r, g, b);
    }

    /** Fills the sky shader's parameter block (layout documented in post/sky.fsh). */
    public void fillSky(float[] p) {
        putRgb(p, 0, zenith.resolved());
        p[3] = mode.index();
        putRgb(p, 4, horizon.resolved());
        MinecraftClient client = MinecraftClient.getInstance();
        float ticks = client.world != null ? (client.world.getTime() % 72000L) + dev.voidvisuals.render.FrameState.tickDelta : 0f;
        p[7] = ticks / 20f;
        putRgb(p, 8, sunset.resolved());
        p[11] = sunsetStrength.get().floatValue();
        putRgb(p, 12, accentA.resolved());
        p[15] = accentIntensity.get().floatValue();
        putRgb(p, 16, accentB.resolved(0.3f));
        p[19] = auroraSpeed.get().floatValue();
        putRgb(p, 20, starColor.resolved());
        p[23] = stars.get() ? starBrightness.get().floatValue() : 0f;
        p[24] = SkyState.sunX();
        p[25] = SkyState.sunY();
        p[26] = 0f;
        p[27] = daylight();
        p[28] = starAmount.get().floatValue();
        p[29] = twinkle.get().floatValue();
        p[30] = 1f - SkyState.clearness;
        p[31] = SkyState.starAngle;
    }

    private static void putRgb(float[] p, int at, int color) {
        p[at] = ColorUtil.red(color) / 255f;
        p[at + 1] = ColorUtil.green(color) / 255f;
        p[at + 2] = ColorUtil.blue(color) / 255f;
    }

    private void applyPreset(int index) {
        switch (index) {
            case 0 -> dune("Aurora", 0xFFA8793F, 0xFFF0D090, 0xFFFF9A3C, 0.8, 0xFFFFC861, 0xFFFF7A2E, 1.0, 0.12, 1.0);
            case 1 -> dune("Galaxy", 0xFF0F0A04, 0xFF3A2610, 0xFFFF9A3C, 0.5, 0xFFE8A23C, 0xFFB5482A, 1.0, 0.2, 1.3);
            case 2 -> dune("Storm", 0xFF5E4220, 0xFFB98A4A, 0xFFFFC46B, 0.5, 0xFFF7D48A, 0xFFD9853B, 0.45, 0.0, 0.0);
            case 3 -> look("Galaxy", 0xFF05030F, 0xFF1A1033, 0xFF6A3CFF, 0.4, 0xFF7B3CFF, 0xFF2EC5FF, 1.0, 0.22, 1.4, 0xFFFFFFFF);
            case 4 -> look("Gradient", 0xFF3B2D6B, 0xFFFF9A6B, 0xFFFF5E3A, 1.0, 0xFFFFB36B, 0xFFFF6B9A, 1.0, 0.08, 0.8, 0xFFFFE9D6);
            case 5 -> look("Void", 0xFF120104, 0xFF4A0609, 0xFFFF2A1F, 0.9, 0xFFB3121B, 0xFF5A0A2E, 1.2, 0.1, 1.0, 0xFFFFC2C2);
            case 6 -> look("Aurora", 0xFF032B4A, 0xFF2C9CC9, 0xFF7FE0FF, 0.6, 0xFF2EF2C2, 0xFF2E7BFF, 0.9, 0.12, 1.0, 0xFFE0F7FF);
            case 7 -> look("Gradient", 0xFFC9D3E0, 0xFFF2F4F7, 0xFFFFE3D1, 0.5, 0xFFE8ECF2, 0xFFD5DDE8, 0.5, 0.05, 0.3, 0xFFFFFFFF);
            case 8 -> look("Storm", 0xFF021A1C, 0xFF06393A, 0xFF2EE6C8, 0.3, 0xFF34F5DA, 0xFF0FA3B0, 1.2, 0.08, 0.8, 0xFFD8FFF8);
            case 9 -> look("Storm", 0xFF1A0C02, 0xFF3D1E05, 0xFFFFB347, 0.6, 0xFFFFA62B, 0xFFFF5E1A, 1.3, 0.05, 0.6, 0xFFFFE6C2);
            case 10 -> look("Storm", 0xFF0C0620, 0xFF22123F, 0xFFB57BFF, 0.4, 0xFFA56BFF, 0xFF5B3CFF, 1.25, 0.1, 0.9, 0xFFEBDDFF);
            case 11 -> look("Storm", 0xFF6E7378, 0xFFA9AEB3, 0xFFE6E6E6, 0.2, 0xFFE9EDF0, 0xFFC7CCD1, 0.55, 0.0, 0.0, 0xFFFFFFFF);
            case 12 -> look("Gradient", 0xFF2E2350, 0xFFE8857A, 0xFFFF9E6B, 0.9, 0xFFFFB3C7, 0xFFFF8AA0, 0.6, 0.06, 0.7, 0xFFFFE9F0);
            case 13 -> look("Gradient", 0xFFB9C2CC, 0xFFE9EDF2, 0xFFF2F4F7, 0.2, 0xFFFFFFFF, 0xFFDDE3EA, 0.4, 0.0, 0.0, 0xFFFFFFFF);
            default -> look("Gradient", 0xFFEBC3D6, 0xFFFBE4EE, 0xFFFFE9F2, 0.3, 0xFFFFFFFF, 0xFFF5D0E0, 0.4, 0.0, 0.0, 0xFFFFFFFF);
        }
    }

    private void dune(String m, int z, int h, int s, double ss, int a, int b, double ai, double amount, double bright) {
        look(m, z, h, s, ss, a, b, ai, amount, bright, 0xFFFFEFCB);
        cloudColor.set(DUNE_CLOUDS);
    }

    private void look(String m, int z, int h, int s, double ss, int a, int b, double ai, double amount, double bright, int star) {
        mode.set(m);
        zenith.set(z);
        horizon.set(h);
        sunset.set(s);
        sunsetStrength.set(ss);
        accentA.set(a);
        accentB.set(b);
        accentIntensity.set(ai);
        stars.set(true);
        starAmount.set(amount);
        starBrightness.set(bright);
        starColor.set(star);
        if (cloudColor.get() == DUNE_CLOUDS) {
            cloudColor.set(0x00FFFFFF);
        }
    }
}
