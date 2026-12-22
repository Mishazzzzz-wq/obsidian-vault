package dev.voidvisuals.schematic;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/** How quickly to turn and place, from 1 (at once, as fast as the game allows) to 10 (slow and smooth). */
public record Pace(int level) {
    /** Ticks between two blocks. */
    public int delay() {
        return Math.round((level - 1) * 1.3f);
    }

    /** Turns by one tick's worth: slower the closer it gets, so it doesn't snap. */
    public void turn(ClientPlayerEntity self, float yaw, float pitch) {
        float yawLeft = MathHelper.wrapDegrees(yaw - self.getYaw());
        float pitchLeft = pitch - self.getPitch();
        float share = 1;
        if (level > 1) {
            float left = (float) Math.hypot(yawLeft, pitchLeft);
            float step = Math.clamp(left * (0.7f - 0.045f * level), 1f, 70f - 6f * level);
            share = left <= step ? 1 : step / left;
        }
        self.setYaw(self.getYaw() + yawLeft * share);
        self.setPitch(MathHelper.clamp(self.getPitch() + pitchLeft * share, -90f, 90f));
    }
}
