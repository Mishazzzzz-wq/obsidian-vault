package dev.voidvisuals.cosmetic;

import dev.voidvisuals.module.impl.utility.Freecam;
import dev.voidvisuals.render.world.WorldDraw;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * World-pass cosmetics: pets (they roam beside their owner rather than being attached to a model
 * part) and, in first person, your own aura (your model is not drawn then). Everything worn on the
 * body is drawn by {@link CosmeticFeature} on the posed player model. Also draws the wardrobe into
 * the menu preview when there is no player to draw it on (title screen).
 */
public final class CosmeticRenderer {
    private static final Brush BRUSH = new Brush();
    private static final WorldSink WORLD_SINK = new WorldSink();
    private static final Pose POSE = new Pose();
    private static final Pose PREVIEW_POSE = new Pose();
    /** Per player: pet x, y, z, yaw and the last time it was drawn (seconds). */
    private static final Int2ObjectOpenHashMap<double[]> PETS = new Int2ObjectOpenHashMap<>();
    private static long lastNanos = dev.voidvisuals.ui.anim.UiClock.nanoTime();

    private CosmeticRenderer() {
    }

    /** World pass: called from the Cosmetics module while it is enabled. */
    public static void renderWorld(WorldDraw draw) {
        MinecraftClient client = MinecraftClient.getInstance();
        long now = dev.voidvisuals.ui.anim.UiClock.nanoTime();
        float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        if (client.world == null || client.player == null) {
            PETS.clear();
            return;
        }
        float td = draw.tickDelta();
        boolean ownBodyHidden = !client.gameRenderer.getCamera().isThirdPerson() && !Freecam.active
                && client.getCameraEntity() == client.player;
        double seconds = now / 1e9;
        for (PlayerEntity player : client.world.getPlayers()) {
            if (player.isInvisible() || player.isSpectator()) {
                continue;
            }
            Look look = Looks.of(player.getId());
            if (look == null) {
                continue;
            }
            Cosmetic pet = look.equipped(Slot.PETS);
            Cosmetic aura = player == client.player && ownBodyHidden ? look.equipped(Slot.AURAS) : null;
            if (pet == null && aura == null) {
                continue;
            }
            Vec3d pos = player.getLerpedPos(td);
            Pose p = POSE;
            p.preview = false;
            p.bodyYaw = MathHelper.lerpAngleDegrees(td, player.lastBodyYaw, player.bodyYaw);
            p.time = (player.age + td) / 20f;
            p.speed = (float) Math.hypot(player.getX() - player.lastX, player.getZ() - player.lastZ);
            p.lift = (float) (player.getY() - player.lastY);
            if (pet != null) {
                follow(player, pos, p, dt, seconds);
            }
            WORLD_SINK.begin(draw, pos.x, pos.y, pos.z);
            if (pet != null) {
                draw(WORLD_SINK, look, pet, p);
            }
            if (aura != null) {
                draw(WORLD_SINK, look, aura, p);
            }
        }
        if (PETS.size() > 64) {
            PETS.int2ObjectEntrySet().removeIf(e -> seconds - e.getValue()[4] > 10);
        }
    }

    /** Pets follow a spot by their owner's left shoulder with exponential smoothing. */
    private static void follow(PlayerEntity player, Vec3d pos, Pose p, float dt, double seconds) {
        double yawRad = Math.toRadians(p.bodyYaw);
        double sx = pos.x + Math.cos(yawRad) * 0.8 + Math.sin(yawRad) * 0.4;
        double sz = pos.z + Math.sin(yawRad) * 0.8 - Math.cos(yawRad) * 0.4;
        double sy = pos.y + 1.7;
        double[] s = PETS.get(player.getId());
        if (s == null || Math.abs(s[0] - sx) + Math.abs(s[2] - sz) + Math.abs(s[1] - sy) > 12) {
            s = new double[]{sx, sy, sz, p.bodyYaw, seconds};
            PETS.put(player.getId(), s);
        }
        double k = 1 - Math.exp(-dt * 3.5);
        double ox = s[0];
        double oz = s[2];
        s[0] += (sx - s[0]) * k;
        s[1] += (sy - s[1]) * k;
        s[2] += (sz - s[2]) * k;
        s[4] = seconds;
        double mx = s[0] - ox;
        double mz = s[2] - oz;
        float faceYaw = mx * mx + mz * mz > 1e-6 ? (float) Math.toDegrees(Math.atan2(-mx, mz)) : p.bodyYaw;
        s[3] = s[3] + MathHelper.wrapDegrees(faceYaw - (float) s[3]) * Math.min(1, dt * 6);
        p.petX = (float) (s[0] - pos.x);
        p.petY = (float) (s[1] - pos.y);
        p.petZ = (float) (s[2] - pos.z);
        p.petYaw = (float) s[3];
    }

    private static void draw(Sink sink, Look look, Cosmetic c, Pose p) {
        Style style = look.style(c);
        Brush b = BRUSH.begin(sink, style, p.time);
        b.translate(style.offsetX, style.offsetY, style.offsetZ);
        b.scale(style.scale);
        c.draw(b, p);
    }

    /**
     * Menu preview without a player (title screen): the wardrobe on a standing rest pose. There is
     * one hand, so of the weapons only the wanted type is drawn, or the first one worn when null.
     */
    public static void renderPreview(GuiMesh mesh, float time, WeaponType wanted) {
        Pose p = PREVIEW_POSE;
        p.preview = true;
        p.bodyYaw = 0f;
        p.time = time;
        p.speed = 0f;
        p.lift = 0f;
        p.capeSwing = 8f + 3f * (float) Math.sin(time * 1.3f);
        p.petX = 0.75f;
        p.petY = 1.65f;
        p.petZ = -0.25f;
        p.petYaw = 0f;
        Look look = Looks.LOCAL;
        WeaponType held = wanted != null ? wanted : WeaponRenderer.firstEquipped();
        for (Slot slot : Slot.values()) {
            Cosmetic c = slot.equippable() ? look.equipped(slot) : null;
            WeaponType type = WeaponType.of(slot);
            if (c == null || type != null && type != held) {
                continue;
            }
            Style style = look.style(c);
            Brush b = BRUSH.begin(mesh, style, p.time);
            switch (c.anchor()) {
                // Rest pose: the neck pivot sits 1.5 blocks above the feet.
                case HEAD, BODY -> b.translate(0f, 1.5f, 0f);
                case FEET, WORLD -> {
                }
                // In the right hand at the hip: pointing forward and up, tridents straight up.
                case HAND -> b.translate(-0.375f, 0.72f, 0.06f).rotX(type == WeaponType.TRIDENT ? 0f : 1.2f)
                        .rotY((float) (Math.PI / 2));
            }
            if (type != null) {
                b.scale(type.size());
            }
            b.translate(style.offsetX, style.offsetY, style.offsetZ);
            b.scale(style.scale);
            c.draw(b, p);
        }
    }
}
