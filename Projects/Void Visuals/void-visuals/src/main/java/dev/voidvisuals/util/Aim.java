package dev.voidvisuals.util;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Turns the player for modules that play by themselves. */
public final class Aim {
    /** Degrees turned per tick at most. */
    public static final float TURN = 30f;

    private Aim() {
    }

    /** Turns by one tick's worth. Returns whether it faces that way now. */
    public static boolean turn(PlayerEntity self, float yaw, float pitch) {
        float yawLeft = MathHelper.wrapDegrees(yaw - self.getYaw());
        float pitchLeft = pitch - self.getPitch();
        self.setYaw(self.getYaw() + MathHelper.clamp(yawLeft, -TURN, TURN));
        self.setPitch(MathHelper.clamp(self.getPitch() + MathHelper.clamp(pitchLeft, -TURN, TURN), -90f, 90f));
        return Math.abs(yawLeft) <= TURN && Math.abs(pitchLeft) <= TURN;
    }

    public static boolean at(PlayerEntity self, Vec3d point) {
        Vec3d to = point.subtract(self.getEyePos());
        return turn(self, (float) Math.toDegrees(Math.atan2(-to.x, to.z)), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalLength())));
    }
}
