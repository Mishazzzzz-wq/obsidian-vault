package dev.voidvisuals.render.sky;

import net.minecraft.client.render.state.SkyRenderState;

/** Vanilla's per-frame sky values, copied when vanilla extracts them (see SkyRenderingMixin). */
public final class SkyState {
    /** Sun angle in radians (vanilla rotation about X after a -90 degree Y turn). */
    public static float sunAngle;
    public static float starAngle;
    /** 1 = clear sky, 0 = full rain. */
    public static float clearness = 1f;
    public static float starBrightness;
    public static int skyColor;

    private SkyState() {
    }

    public static void capture(SkyRenderState state) {
        sunAngle = state.sunAngle;
        starAngle = state.starAngle;
        clearness = state.rainGradient;
        starBrightness = state.starBrightness;
        skyColor = state.skyColor;
    }

    /** Unit vector toward the sun: (-sin a, cos a, 0). */
    public static float sunX() {
        return -(float) Math.sin(sunAngle);
    }

    public static float sunY() {
        return (float) Math.cos(sunAngle);
    }
}
