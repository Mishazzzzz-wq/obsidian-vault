package dev.voidvisuals.character;

import dev.voidvisuals.cosmetic.Brush;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;

/**
 * The animated pose of the six vanilla parts, captured from the player model after vanilla (and
 * emotes) set its angles. Stored in pose space so characters can be drawn by a {@link Brush}.
 */
public final class Rig {
    private final float[] x = new float[6];
    private final float[] y = new float[6];
    private final float[] z = new float[6];
    private final float[] pitch = new float[6];
    private final float[] yaw = new float[6];
    private final float[] roll = new float[6];
    /** How far a cloak hangs away from the back, in degrees. */
    public float capeSwing = 8f;
    /** False while an elytra takes the cloak's place. */
    public boolean cape = true;

    public Rig() {
        rest();
    }

    /** Standing still with arms down. */
    public Rig rest() {
        capeSwing = 8f;
        cape = true;
        for (Part p : Part.RIGGED) {
            int i = p.ordinal();
            x[i] = p.restX;
            y[i] = p.restY;
            z[i] = p.restZ;
            pitch[i] = 0f;
            yaw[i] = 0f;
            roll[i] = 0f;
        }
        return this;
    }

    public void capture(BipedEntityModel<?> model) {
        set(Part.HEAD, model.head);
        set(Part.BODY, model.body);
        set(Part.RIGHT_ARM, model.rightArm);
        set(Part.LEFT_ARM, model.leftArm);
        set(Part.RIGHT_LEG, model.rightLeg);
        set(Part.LEFT_LEG, model.leftLeg);
    }

    private void set(Part p, ModelPart m) {
        int i = p.ordinal();
        // Model space is pixels with Y and Z flipped relative to pose space.
        x[i] = m.originX / 16f;
        y[i] = 1.501f - m.originY / 16f;
        z[i] = -m.originZ / 16f;
        pitch[i] = m.pitch;
        yaw[i] = m.yaw;
        roll[i] = m.roll;
    }

    /** Moves the brush to the part's pivot and turns it with the part. */
    public void apply(Brush b, Part p) {
        int i = p.ordinal();
        b.translate(x[i], y[i], z[i]);
        rotate(b, p);
    }

    /** Only the part's rotation (flipped into pose space: Rz(-roll) Ry(-yaw) Rx(pitch)). */
    public void rotate(Brush b, Part p) {
        int i = p.ordinal();
        b.rotZ(-roll[i]).rotY(-yaw[i]).rotX(pitch[i]);
    }

    public float pitch(Part p) {
        return pitch[p.ordinal()];
    }

    /** How far the part's pivot moved from rest (for example when sneaking). */
    public float dx(Part p) {
        return x[p.ordinal()] - p.restX;
    }

    public float dy(Part p) {
        return y[p.ordinal()] - p.restY;
    }

    public float dz(Part p) {
        return z[p.ordinal()] - p.restZ;
    }
}
