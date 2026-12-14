package dev.voidvisuals.cosmetic;

import dev.voidvisuals.render.world.WorldDraw;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Draws the equipped cosmetics on your own player (world pass) and on the menu preview. Only your
 * client draws them; nothing is sent to the server.
 */
public final class CosmeticRenderer {
    private static final Brush BRUSH = new Brush();
    private static final WorldSink WORLD_SINK = new WorldSink();
    private static final Pose POSE = new Pose();
    private static final Pose PREVIEW_POSE = new Pose();

    // Smoothed state carried between frames.
    private static float capeSwing = 6f;
    private static double petX = Double.NaN;
    private static double petY;
    private static double petZ;
    private static float petYaw;
    private static long lastNanos = dev.voidvisuals.ui.anim.UiClock.nanoTime();

    private CosmeticRenderer() {
    }

    /** World pass: called from the Cosmetics module while it is enabled. */
    public static void renderWorld(WorldDraw draw) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        long now = dev.voidvisuals.ui.anim.UiClock.nanoTime();
        float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        if (player == null || player.isInvisible()) {
            return;
        }
        float td = draw.tickDelta();
        Vec3d pos = player.getLerpedPos(td);
        Pose p = POSE;
        p.preview = false;
        float spin = Emotes.yawOffset();
        p.bodyYaw = MathHelper.lerpAngleDegrees(td, player.lastBodyYaw, player.bodyYaw) + spin;
        p.headYaw = MathHelper.lerpAngleDegrees(td, player.lastHeadYaw, player.headYaw) + spin;
        p.pitch = player.getPitch(td);
        p.sneaking = player.isInSneakingPose();
        p.neckY = player.getStandingEyeHeight() - 0.12f - Emotes.drop();
        Vec3d vel = player.getVelocity();
        p.speed = (float) Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        p.lift = (float) vel.y;
        p.time = (player.age + td) / 20f;
        p.walk = player.limbAnimator.getAnimationProgress(td);

        // Cape swing follows forward speed, like vanilla's cape, smoothed.
        double yawRad = Math.toRadians(p.bodyYaw);
        float forward = (float) (vel.x * -Math.sin(yawRad) + vel.z * Math.cos(yawRad));
        float target = MathHelper.clamp(6f + Math.max(0f, forward) * 220f + Math.max(0f, -p.lift) * 60f, 6f, 85f);
        if (p.sneaking) {
            target += 20f;
        }
        capeSwing += (target - capeSwing) * (1f - (float) Math.exp(-dt * 8f));
        p.capeSwing = capeSwing;

        // Pet follows a spot by your left shoulder with exponential smoothing.
        double sx = pos.x + Math.cos(yawRad) * 0.8 + Math.sin(yawRad) * 0.4;
        double sz = pos.z + Math.sin(yawRad) * 0.8 - Math.cos(yawRad) * 0.4;
        double sy = pos.y + 1.7;
        if (Double.isNaN(petX) || Math.abs(petX - sx) + Math.abs(petZ - sz) + Math.abs(petY - sy) > 12) {
            petX = sx;
            petY = sy;
            petZ = sz;
        }
        double k = 1 - Math.exp(-dt * 3.5);
        double ox = petX;
        double oz = petZ;
        petX += (sx - petX) * k;
        petY += (sy - petY) * k;
        petZ += (sz - petZ) * k;
        double mx = petX - ox;
        double mz = petZ - oz;
        float faceYaw = mx * mx + mz * mz > 1e-6 ? (float) Math.toDegrees(Math.atan2(-mx, mz)) : p.bodyYaw;
        petYaw = petYaw + MathHelper.wrapDegrees(faceYaw - petYaw) * (float) Math.min(1, dt * 6);
        p.petX = (float) (petX - pos.x);
        p.petY = (float) (petY - pos.y);
        p.petZ = (float) (petZ - pos.z);
        p.petYaw = petYaw;

        boolean firstPerson = client.options.getPerspective().isFirstPerson();
        WORLD_SINK.begin(draw, pos.x, pos.y, pos.z);
        drawAll(WORLD_SINK, p, firstPerson);
    }

    /** Menu preview: draws the wardrobe into a projected GUI mesh. */
    public static void renderPreview(GuiMesh mesh, float time) {
        Pose p = PREVIEW_POSE;
        p.preview = true;
        p.bodyYaw = 0f;
        p.headYaw = 0f;
        p.pitch = 0f;
        p.sneaking = false;
        p.neckY = 1.5f;
        p.speed = 0f;
        p.lift = 0f;
        p.time = time;
        p.capeSwing = 8f + 3f * (float) Math.sin(time * 1.3f);
        p.petX = 0.75f;
        p.petY = 1.65f;
        p.petZ = -0.25f;
        p.petYaw = 0f;
        drawAll(mesh, p, false);
    }

    private static void drawAll(Sink sink, Pose p, boolean firstPerson) {
        Wardrobe wardrobe = Wardrobe.get();
        for (Slot slot : Slot.values()) {
            if (!slot.equippable()) {
                continue;
            }
            Cosmetic c = wardrobe.equipped(slot);
            if (c == null) {
                continue;
            }
            // In first person only pets and auras make sense; the rest would sit inside the camera.
            if (firstPerson && slot != Slot.PETS && slot != Slot.AURAS) {
                continue;
            }
            Style style = wardrobe.style(c);
            Brush b = BRUSH.begin(sink, style, p.time);
            anchor(b, c.anchor(), p);
            b.translate(style.offsetX, style.offsetY, style.offsetZ);
            b.scale(style.scale);
            c.draw(b, p);
        }
    }

    private static void anchor(Brush b, Anchor anchor, Pose p) {
        switch (anchor) {
            case HEAD -> b.translate(0f, p.neckY, 0f)
                    .rotY((float) Math.toRadians(-p.headYaw))
                    .rotX((float) Math.toRadians(p.pitch));
            case BODY -> {
                b.translate(0f, p.neckY, 0f).rotY((float) Math.toRadians(-p.bodyYaw));
                if (p.sneaking) {
                    b.rotX(0.5f);
                }
            }
            case FEET -> b.rotY((float) Math.toRadians(-p.bodyYaw));
            case WORLD -> {
            }
        }
    }
}
