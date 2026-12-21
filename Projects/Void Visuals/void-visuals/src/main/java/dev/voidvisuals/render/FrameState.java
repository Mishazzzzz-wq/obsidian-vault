package dev.voidvisuals.render;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Per-frame camera data captured at the start of world rendering. Shared by the sky shader, post
 * effects (depth reconstruction) and world-space billboards. Mutated in place; never reallocated.
 */
public final class FrameState {
    /** World-to-view rotation (no translation): positions are camera-relative. */
    public static final Matrix4f VIEW = new Matrix4f();
    /** The projection used for the world, including view bobbing and damage tilt. */
    public static final Matrix4f PROJECTION = new Matrix4f();
    public static final Matrix4f VIEW_PROJ = new Matrix4f();
    public static final Matrix4f INV_VIEW_PROJ = new Matrix4f();
    public static final Quaternionf CAMERA_ROTATION = new Quaternionf();
    /** Camera right / up vectors in world space, for camera-facing sprites. */
    public static final Vector3f RIGHT = new Vector3f(1, 0, 0);
    public static final Vector3f UP = new Vector3f(0, 1, 0);

    public static Vec3d cameraPos = Vec3d.ZERO;
    public static float tickDelta;
    /** True from the moment a world frame starts until the GUI is drawn; post passes check it. */
    public static boolean worldFrame;

    private FrameState() {
    }

    public static void capture(Camera camera, Matrix4f view, Matrix4f projection, float delta) {
        VIEW.set(view);
        PROJECTION.set(projection);
        PROJECTION.mul(VIEW, VIEW_PROJ);
        VIEW_PROJ.invert(INV_VIEW_PROJ);
        CAMERA_ROTATION.set(camera.getRotation());
        RIGHT.set(1, 0, 0).rotate(CAMERA_ROTATION);
        UP.set(0, 1, 0).rotate(CAMERA_ROTATION);
        cameraPos = camera.getCameraPos();
        tickDelta = delta;
        worldFrame = true;
    }
}
