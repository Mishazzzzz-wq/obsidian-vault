package dev.voidvisuals.render;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/**
 * Short camera shake for shockwaves. "Trauma" decays over time; the shake is the square of trauma so
 * small bumps stay subtle. Applied in GameRenderer's hurt-tilt step, so it only moves the camera
 * image: the player's actual look direction (and what the server sees) never changes.
 */
public final class CameraShake {
    private static float trauma;
    private static long lastNanos = System.nanoTime();

    private CameraShake() {
    }

    public static void add(float amount) {
        trauma = Math.min(1f, trauma + amount);
    }

    public static void apply(MatrixStack matrices, float strength) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;
        trauma = Math.max(0f, trauma - dt * 1.6f);
        if (trauma <= 0f || strength <= 0f) {
            return;
        }
        float shake = trauma * trauma * strength;
        double t = now / 1.0e9;
        float yaw = (float) (Math.sin(t * 41.0) * 0.6 + Math.sin(t * 73.0) * 0.4) * 2.2f * shake;
        float pitch = (float) (Math.sin(t * 37.0 + 1.7) * 0.6 + Math.sin(t * 89.0) * 0.4) * 2.2f * shake;
        float roll = (float) (Math.sin(t * 53.0 + 0.6)) * 1.6f * shake;
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
    }
}
