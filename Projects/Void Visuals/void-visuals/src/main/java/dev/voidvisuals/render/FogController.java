package dev.voidvisuals.render;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.module.impl.visuals.Atmosphere;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import org.joml.Vector4f;

/**
 * Central fog adjustment, called once per frame with vanilla's computed fog (see FogRendererMixin).
 * Combines Atmosphere, Custom Sky (horizon blending), Clear View and Pale. Results are left in the
 * static fields so the mixin can pass them on without allocating.
 *
 * <p>Blindness, darkness and powder snow fog are gameplay mechanics and are always left untouched.
 */
public final class FogController {
    private static final float FAR = 1.0e7f;

    public static float envStart;
    public static float envEnd;
    public static float rdStart;
    public static float rdEnd;
    public static float skyEnd;
    public static float cloudEnd;

    private FogController() {
    }

    public static void apply(Camera camera, Vector4f color, float envStart0, float envEnd0, float rdStart0, float rdEnd0, float skyEnd0, float cloudEnd0) {
        envStart = envStart0;
        envEnd = envEnd0;
        rdStart = rdStart0;
        rdEnd = rdEnd0;
        skyEnd = skyEnd0;
        cloudEnd = cloudEnd0;

        Entity focused = camera.getFocusedEntity();
        if (focused instanceof LivingEntity living
                && (living.hasStatusEffect(StatusEffects.BLINDNESS) || living.hasStatusEffect(StatusEffects.DARKNESS))) {
            return;
        }
        CameraSubmersionType submersion = camera.getSubmersionType();
        Atmosphere atmosphere = Modules.ATMOSPHERE;
        boolean atmos = atmosphere.isEnabled();
        switch (submersion) {
            case POWDER_SNOW -> {
                return;
            }
            case WATER -> {
                float distance = 0f;
                if (atmos && atmosphere.waterOverride()) {
                    distance = atmosphere.waterDistance();
                    tint(color, atmosphere.waterColor());
                }
                if (Modules.CLEAR_VIEW.isEnabled() && Modules.CLEAR_VIEW.water()) {
                    distance = Math.max(distance, Modules.CLEAR_VIEW.waterDistance());
                }
                if (distance > 0f) {
                    envStart = Math.min(envStart, distance * 0.1f);
                    envEnd = distance;
                }
                return;
            }
            case LAVA -> {
                float distance = 0f;
                if (atmos && atmosphere.lavaOverride()) {
                    distance = atmosphere.lavaDistance();
                    tint(color, atmosphere.lavaColor());
                }
                if (Modules.CLEAR_VIEW.isEnabled() && Modules.CLEAR_VIEW.lava()) {
                    distance = Math.max(distance, Modules.CLEAR_VIEW.lavaDistance());
                }
                if (distance > 0f) {
                    envStart = 0f;
                    envEnd = distance;
                }
                return;
            }
            default -> {
            }
        }

        // Open air.
        boolean skyBlend = Modules.CUSTOM_SKY.blendsFog();
        if (atmos) {
            switch (atmosphere.colorModeIndex()) {
                case 1 -> {
                    if (skyBlend) {
                        setRgb(color, Modules.CUSTOM_SKY.fogColor());
                    }
                }
                case 2 -> tint(color, atmosphere.customColor());
                default -> {
                }
            }
            if (atmosphere.noFog()) {
                envStart = FAR;
                envEnd = FAR;
                rdStart = FAR;
                rdEnd = FAR;
                skyEnd = FAR;
                cloudEnd = FAR;
            } else {
                float rd = MinecraftClient.getInstance().options.getClampedViewDistance() * 16f;
                rdStart = rd * atmosphere.startFraction();
                rdEnd = rd * atmosphere.endFraction();
                float density = atmosphere.density();
                if (density <= 0.001f) {
                    envStart = FAR;
                    envEnd = FAR;
                } else {
                    envStart = envStart0 / density;
                    envEnd = envEnd0 / density;
                }
                color.w = Math.min(1f, Math.max(0.05f, density));
            }
        } else if (skyBlend) {
            setRgb(color, Modules.CUSTOM_SKY.fogColor());
        }
        if (Modules.PALE.isEnabled()) {
            float w = Modules.PALE.fogWhiteness();
            color.x += (0.93f - color.x) * w;
            color.y += (0.94f - color.y) * w;
            color.z += (0.96f - color.z) * w;
        }
    }

    private static void setRgb(Vector4f color, int argb) {
        color.x = ColorUtil.red(argb) / 255f;
        color.y = ColorUtil.green(argb) / 255f;
        color.z = ColorUtil.blue(argb) / 255f;
    }

    /** Blends toward a color by its alpha. */
    private static void tint(Vector4f color, int argb) {
        float k = ColorUtil.alpha(argb) / 255f;
        color.x += (ColorUtil.red(argb) / 255f - color.x) * k;
        color.y += (ColorUtil.green(argb) / 255f - color.y) * k;
        color.z += (ColorUtil.blue(argb) / 255f - color.z) * k;
    }
}
