package dev.voidvisuals.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;

/**
 * Local-only emotes. They change how your own player model is posed on your screen; nothing is
 * sent to the server and other players see nothing.
 */
public final class Emotes {
    public enum Emote {
        WAVE("Wave", 2.5f), DAB("Dab", 2.0f), SIT("Sit", -1f), SPIN("Spin", 2.0f), CLAP("Clap", 2.5f);

        private final String label;
        private final float seconds;

        Emote(String label, float seconds) {
            this.label = label;
            this.seconds = seconds;
        }

        public String label() {
            return label;
        }
    }

    private static Emote current;
    private static long startNanos;

    private Emotes() {
    }

    public static void play(Emote emote) {
        current = emote;
        startNanos = dev.voidvisuals.ui.anim.UiClock.nanoTime();
    }

    public static void stop() {
        current = null;
    }

    public static Emote current() {
        return current;
    }

    private static float elapsed() {
        return (dev.voidvisuals.ui.anim.UiClock.nanoTime() - startNanos) / 1e9f;
    }

    /** Called each client tick: timed emotes end, and sitting ends when you move. */
    public static void tick(ClientPlayerEntity player) {
        if (current == null) {
            return;
        }
        if (current.seconds > 0 && elapsed() > current.seconds) {
            current = null;
            return;
        }
        if (player != null && (player.input.getMovementInput().lengthSquared() > 0.01f || player.isSneaking() || !player.isOnGround())) {
            if (current == Emote.SIT || elapsed() > 0.3f) {
                current = null;
            }
        }
    }

    public static void openWheel() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen == null && client.player != null) {
            client.setScreen(new EmoteWheelScreen());
        }
    }

    /** Extra body yaw (degrees) for cosmetics to follow a spin. */
    public static float yawOffset() {
        return current == Emote.SPIN ? elapsed() * 360f * 1.5f : 0f;
    }

    /** How far the body is lowered (blocks), so cosmetics follow a sit. */
    public static float drop() {
        return current == Emote.SIT ? Math.min(1f, elapsed() * 4f) * 0.6f : 0f;
    }

    /** Poses the model; called after vanilla setAngles for your own player only. */
    public static void apply(PlayerEntityModel model) {
        Emote e = current;
        if (e == null) {
            return;
        }
        float t = elapsed();
        float in = Math.min(1f, t * 5f);
        ModelPart ra = model.rightArm;
        ModelPart la = model.leftArm;
        switch (e) {
            case WAVE -> {
                ra.pitch = lerp(ra.pitch, -2.7f, in);
                ra.roll = lerp(ra.roll, -0.3f + 0.45f * (float) Math.sin(t * 12f), in);
                ra.yaw = 0f;
            }
            case DAB -> {
                model.head.pitch = lerp(model.head.pitch, 0.7f, in);
                model.head.yaw = lerp(model.head.yaw, -0.6f, in);
                ra.pitch = lerp(ra.pitch, -2.2f, in);
                ra.yaw = lerp(ra.yaw, -0.6f, in);
                la.pitch = lerp(la.pitch, -1.7f, in);
                la.yaw = lerp(la.yaw, -1.1f, in);
            }
            case SIT -> {
                model.getRootPart().originY += 10f * in;
                model.rightLeg.pitch = lerp(model.rightLeg.pitch, -1.45f, in);
                model.leftLeg.pitch = lerp(model.leftLeg.pitch, -1.45f, in);
                model.rightLeg.yaw = 0.15f;
                model.leftLeg.yaw = -0.15f;
                ra.pitch = lerp(ra.pitch, -0.6f, in);
                la.pitch = lerp(la.pitch, -0.6f, in);
            }
            case SPIN -> {
                model.getRootPart().yaw += (float) Math.toRadians(yawOffset());
                ra.roll = lerp(ra.roll, 1.2f, in);
                la.roll = lerp(la.roll, -1.2f, in);
            }
            case CLAP -> {
                float c = 0.35f + 0.3f * (float) Math.sin(t * 16f);
                ra.pitch = lerp(ra.pitch, -1.4f, in);
                la.pitch = lerp(la.pitch, -1.4f, in);
                ra.yaw = lerp(ra.yaw, -c, in);
                la.yaw = lerp(la.yaw, c, in);
            }
        }
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
