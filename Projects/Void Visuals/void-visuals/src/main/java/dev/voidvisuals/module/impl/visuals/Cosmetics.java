package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Halo, wings and a China hat on your own player, visible in third person. Only you see them:
 * they are drawn locally and never sent anywhere.
 */
public final class Cosmetics extends Module {
    private static final List<String> COLOR_MODES = List.of(ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW);

    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Cosmetic color source", ColorUtil.MODE_THEME, COLOR_MODES));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Custom color", 0xCCFFFFFF)
            .visibleWhen(() -> colorMode.get().equals(ColorUtil.MODE_CUSTOM)));
    private final BooleanSetting halo = addSetting(new BooleanSetting("Halo", "Glowing ring above your head", true));
    private final NumberSetting haloSize = addSetting(new NumberSetting("Halo Size", "Halo radius", 1, 0.5, 2, 0.05).visibleWhen(halo::get));
    private final BooleanSetting wings = addSetting(new BooleanSetting("Wings", "Animated wings on your back", false));
    private final NumberSetting wingSize = addSetting(new NumberSetting("Wing Size", "Wingspan", 1, 0.5, 2, 0.05).visibleWhen(wings::get));
    private final NumberSetting flapSpeed = addSetting(new NumberSetting("Flap Speed", "Wing beat speed", 1, 0, 3, 0.1).suffix("x").visibleWhen(wings::get));
    private final BooleanSetting chinaHat = addSetting(new BooleanSetting("China Hat", "Cone hat on your head", false));
    private final NumberSetting hatSize = addSetting(new NumberSetting("Hat Size", "Hat width", 1, 0.5, 2, 0.05).visibleWhen(chinaHat::get));

    // Scratch transform state (no allocation per frame).
    private double ox;
    private double oy;
    private double oz;
    private float cosYaw;
    private float sinYaw;
    private float cosPitch;
    private float sinPitch;
    private double tx;
    private double ty;
    private double tz;

    public Cosmetics() {
        super("Cosmetics", "Halo, wings and China hat (only you see them)", Category.VISUALS);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    private int color(float offset, float alphaScale) {
        int c = ColorUtil.resolve(colorMode, color, offset);
        return ColorUtil.fade(c, alphaScale);
    }

    private void render(WorldDraw draw) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || player.isInvisible() || client.options.getPerspective().isFirstPerson()) {
            return;
        }
        float td = draw.tickDelta();
        Vec3d pos = player.getLerpedPos(td);
        float bodyYaw = MathHelper.lerpAngleDegrees(td, player.lastBodyYaw, player.bodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(td, player.lastHeadYaw, player.headYaw);
        float pitch = player.getPitch(td);
        float neck = player.getStandingEyeHeight() - 0.12f;
        float time = (player.age + td) / 20f;
        VertexConsumer vc = draw.color();
        if (chinaHat.get()) {
            frame(pos.x, pos.y + neck, pos.z, headYaw, pitch);
            hat(draw, vc);
        }
        if (wings.get()) {
            float shoulder = player.isInSneakingPose() ? 1.05f : 1.3f;
            frame(pos.x, pos.y + shoulder, pos.z, bodyYaw, player.isInSneakingPose() ? 25f : 0f);
            wings(draw, vc, time);
        }
        if (halo.get()) {
            float s = haloSize.get().floatValue();
            double hy = pos.y + neck + 0.68;
            float r = 0.28f * s;
            float bob = MathHelper.sin(time * 2f) * 0.03f;
            draw.ring(vc, pos.x, hy + bob, pos.z, r, 0.07f * s, color(0f, 0.15f), color(0f, 0.95f), 40);
            VertexConsumer glow = draw.glow();
            for (int i = 0; i < 10; i++) {
                double a = i / 10.0 * Math.PI * 2 + time * 0.8;
                draw.sprite(glow, pos.x + Math.cos(a) * r, hy + bob, pos.z + Math.sin(a) * r, 0.09f * s, color(i / 10f, 0.55f));
            }
        }
    }

    /** Sets up a local frame: origin, yaw (degrees, MC convention) and pitch (degrees, down positive). */
    private void frame(double x, double y, double z, float yawDeg, float pitchDeg) {
        ox = x;
        oy = y;
        oz = z;
        float yaw = -yawDeg * MathHelper.RADIANS_PER_DEGREE;
        float pitch = pitchDeg * MathHelper.RADIANS_PER_DEGREE;
        cosYaw = MathHelper.cos(yaw);
        sinYaw = MathHelper.sin(yaw);
        cosPitch = MathHelper.cos(pitch);
        sinPitch = MathHelper.sin(pitch);
    }

    /** Local (x right, y up, z forward) to world, into tx/ty/tz: rotY(-yaw) * rotX(pitch). */
    private void local(double x, double y, double z) {
        double y1 = y * cosPitch - z * sinPitch;
        double z1 = y * sinPitch + z * cosPitch;
        tx = ox + x * cosYaw + z1 * sinYaw;
        ty = oy + y1;
        tz = oz - x * sinYaw + z1 * cosYaw;
    }

    private void hat(WorldDraw draw, VertexConsumer vc) {
        float s = hatSize.get().floatValue();
        float radius = 0.55f * s;
        float base = 0.5f;
        float apex = base + 0.3f * s;
        int segments = 32;
        local(0, apex, 0);
        double axX = tx;
        double axY = ty;
        double axZ = tz;
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2 / segments;
            double a1 = (i + 1) * Math.PI * 2 / segments;
            local(Math.cos(a0) * radius, base, Math.sin(a0) * radius);
            double x0 = tx;
            double y0 = ty;
            double z0 = tz;
            local(Math.cos(a1) * radius, base, Math.sin(a1) * radius);
            draw.triangle(vc, axX, axY, axZ, x0, y0, z0, tx, ty, tz,
                    color(0f, 0.85f), color(i / (float) segments, 0.45f), color((i + 1) / (float) segments, 0.45f));
        }
        // Bright rim band.
        for (int i = 0; i < segments; i++) {
            double a0 = i * Math.PI * 2 / segments;
            double a1 = (i + 1) * Math.PI * 2 / segments;
            local(Math.cos(a0) * radius, base, Math.sin(a0) * radius);
            double x0 = tx;
            double y0 = ty;
            double z0 = tz;
            local(Math.cos(a1) * radius, base, Math.sin(a1) * radius);
            double x1 = tx;
            double y1 = ty;
            double z1 = tz;
            local(Math.cos(a1) * (radius + 0.03), base - 0.02, Math.sin(a1) * (radius + 0.03));
            double x2 = tx;
            double y2 = ty;
            double z2 = tz;
            local(Math.cos(a0) * (radius + 0.03), base - 0.02, Math.sin(a0) * (radius + 0.03));
            int c = color(i / (float) segments, 1f);
            draw.quad(vc, x0, y0, z0, x1, y1, z1, x2, y2, z2, tx, ty, tz, c, c, c, c);
        }
    }

    private void wings(WorldDraw draw, VertexConsumer vc, float time) {
        float size = wingSize.get().floatValue();
        float flap = MathHelper.sin(time * 4f * flapSpeed.get().floatValue()) * 0.35f + 0.25f;
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < 5; k++) {
                float elevation = (-10f + k * 15f) * MathHelper.RADIANS_PER_DEGREE;
                float length = (0.95f - k * 0.1f) * size;
                float width = 0.13f * size;
                // Feather direction in body space: sideways, rising, swept back; flapped about the spine.
                float spread = flap * (1f - k * 0.08f);
                double dx = side * MathHelper.cos(elevation) * MathHelper.cos(spread);
                double dy = MathHelper.sin(elevation) + MathHelper.sin(spread) * 0.35;
                double dz = -0.35 - MathHelper.sin(spread) * 0.4;
                double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                dx /= len;
                dy /= len;
                dz /= len;
                double rootX = side * 0.08;
                double rootY = -0.05 - k * 0.04;
                double rootZ = -0.2;
                double tipX = rootX + dx * length;
                double tipY = rootY + dy * length;
                double tipZ = rootZ + dz * length;
                local(rootX, rootY + width, rootZ);
                double ax = tx;
                double ay = ty;
                double az = tz;
                local(rootX, rootY - width, rootZ);
                double bx = tx;
                double by = ty;
                double bz = tz;
                local(tipX, tipY - width * 0.25, tipZ);
                double cx = tx;
                double cy = ty;
                double cz = tz;
                local(tipX, tipY + width * 0.25, tipZ);
                float off = k / 5f;
                draw.quad(vc, ax, ay, az, bx, by, bz, cx, cy, cz, tx, ty, tz,
                        color(off, 0.75f), color(off, 0.75f), color(off + 0.2f, 0.15f), color(off + 0.2f, 0.15f));
            }
        }
    }
}
