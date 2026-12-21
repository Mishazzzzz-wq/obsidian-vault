package dev.voidvisuals.cosmetic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.player.PlayerEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emotes pose a player's model for a few seconds. Never sent to the Minecraft server: your own
 * emote is posed locally and, with cosmetics sync on, sent to the cosmetics server so other Void
 * Visuals users see it on your model too (see {@code dev.voidvisuals.sync.CosmeticSync}).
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

        /** The emote with this name, or null (names come from the cosmetics server). */
        public static Emote byName(String name) {
            for (Emote e : values()) {
                if (e.name().equals(name)) {
                    return e;
                }
            }
            return null;
        }
    }

    /** One emote being played, from when, and (for other players) where they stood. */
    private static final class Playing {
        final Emote emote;
        final long startNanos;
        double x = Double.NaN;
        double z;

        Playing(Emote emote) {
            this.emote = emote;
            this.startNanos = dev.voidvisuals.ui.anim.UiClock.nanoTime();
        }

        float elapsed() {
            return (dev.voidvisuals.ui.anim.UiClock.nanoTime() - startNanos) / 1e9f;
        }

        /** A sit lasts until the player moves; nothing lasts longer than a minute. */
        boolean over() {
            float t = elapsed();
            return emote.seconds > 0 ? t > emote.seconds : t > 60f;
        }
    }

    private static Playing local;
    private static final Map<UUID, Playing> REMOTE = new ConcurrentHashMap<>();

    private Emotes() {
    }

    public static void play(Emote emote) {
        local = new Playing(emote);
        dev.voidvisuals.sync.CosmeticSync.get().sendEmote(emote);
    }

    public static void stop() {
        if (local != null) {
            local = null;
            dev.voidvisuals.sync.CosmeticSync.get().sendEmote(null);
        }
    }

    public static Emote current() {
        Playing p = local;
        return p == null ? null : p.emote;
    }

    /** Another player started (or, with null, stopped) an emote. Main thread. */
    public static void playRemote(UUID player, Emote emote) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (emote == null || client.world == null || client.world.getPlayerByUuid(player) == null) {
            REMOTE.remove(player);
            return;
        }
        REMOTE.put(player, new Playing(emote));
    }

    public static void clearRemote() {
        REMOTE.clear();
    }

    /** Called each client tick: emotes end on time, and when the player walks off. */
    public static void tick(ClientPlayerEntity player) {
        Playing p = local;
        if (p != null) {
            if (p.emote.seconds > 0 && p.elapsed() > p.emote.seconds) {
                local = null;
            } else if (player != null && (player.input.getMovementInput().lengthSquared() > 0.01f
                    || player.isSneaking() || !player.isOnGround())
                    && (p.emote == Emote.SIT || p.elapsed() > 0.3f)) {
                // Ended early: tell other mod users so they stop it too.
                stop();
            }
        }
        if (!REMOTE.isEmpty()) {
            MinecraftClient client = MinecraftClient.getInstance();
            REMOTE.entrySet().removeIf(e -> {
                PlayerEntity other = client.world == null ? null : client.world.getPlayerByUuid(e.getKey());
                Playing r = e.getValue();
                if (other == null || r.over()) {
                    return true;
                }
                if (Double.isNaN(r.x)) {
                    r.x = other.getX();
                    r.z = other.getZ();
                    return false;
                }
                double dx = other.getX() - r.x;
                double dz = other.getZ() - r.z;
                return r.elapsed() > 0.3f && dx * dx + dz * dz > 0.04;
            });
        }
    }

    public static void openWheel() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen == null && client.player != null) {
            client.setScreen(new EmoteWheelScreen());
        }
    }

    /** Poses the model of the player with this entity id if they play an emote. Render thread. */
    public static void apply(PlayerEntityModel model, int entityId) {
        Playing p = local;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || entityId != client.player.getId()) {
            if (REMOTE.isEmpty() || client.world == null) {
                return;
            }
            p = client.world.getEntityById(entityId) instanceof PlayerEntity other ? REMOTE.get(other.getUuid()) : null;
        }
        if (p != null) {
            apply(model, p.emote, p.elapsed());
        }
    }

    private static void apply(PlayerEntityModel model, Emote e, float t) {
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
                model.getRootPart().yaw += (float) Math.toRadians(t * 360f * 1.5f);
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
