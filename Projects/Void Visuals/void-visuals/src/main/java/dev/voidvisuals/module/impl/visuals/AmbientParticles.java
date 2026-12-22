package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Random;

/**
 * Drifting dust, falling snow, blinking fireflies, twinkling star motes, or tumbling petals and
 * leaves around the camera.
 * Purely client-side sprites in a fixed pool; nothing enters the vanilla particle system.
 */
public final class AmbientParticles extends Module {
    private static final int MAX = 600;
    private static final List<String> COLOR_MODES = List.of("Auto", ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW);

    private final ModeSetting mode = addSetting(new ModeSetting("Mode", "Particle style", "Dust", List.of("Dust", "Snow", "Fireflies", "Stars", "Petals", "Leaves")));
    private final NumberSetting amount = addSetting(new NumberSetting("Amount", "How many particles", 180, 20, MAX, 10));
    private final NumberSetting radius = addSetting(new NumberSetting("Radius", "Area around you", 14, 6, 32, 1).suffix(" blocks"));
    private final NumberSetting size = addSetting(new NumberSetting("Size", "Sprite size", 0.08, 0.02, 0.3, 0.01));
    private final NumberSetting speed = addSetting(new NumberSetting("Speed", "Motion speed", 1.0, 0.1, 3, 0.1).suffix("x"));
    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Auto picks a natural color per style", "Auto", COLOR_MODES));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Custom color", 0xCCF0CC7E)
            .visibleWhen(() -> colorMode.get().equals(ColorUtil.MODE_CUSTOM)));

    private final double[] x = new double[MAX];
    private final double[] y = new double[MAX];
    private final double[] z = new double[MAX];
    private final double[] px = new double[MAX];
    private final double[] py = new double[MAX];
    private final double[] pz = new double[MAX];
    private final float[] vx = new float[MAX];
    private final float[] vy = new float[MAX];
    private final float[] vz = new float[MAX];
    private final float[] phase = new float[MAX];
    private final Random random = new Random();
    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private int active;
    private int ticks;

    public AmbientParticles() {
        super("Ambient Particles", "Dust, snow, fireflies, stars, petals or leaves around you", Category.VISUALS);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    @Override
    protected void onEnable() {
        active = 0;
    }

    @Override
    protected void onSettingChanged(dev.voidvisuals.setting.Setting<?> setting) {
        if (setting == mode || setting == radius) {
            active = 0;
        }
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) {
            return;
        }
        ticks++;
        Vec3d c = client.gameRenderer.getCamera().getCameraPos();
        float r = radius.get().floatValue();
        int target = (int) (amount.get().intValue() * dev.voidvisuals.VoidVisuals.config().ui().particleShare());
        while (active < target) {
            spawn(active++, c, r, false);
        }
        active = Math.min(active, target);
        float s = speed.get().floatValue();
        int m = mode.index();
        for (int i = 0; i < active; i++) {
            px[i] = x[i];
            py[i] = y[i];
            pz[i] = z[i];
            switch (m) {
                case 1 -> { // snow: fall with a gentle sway
                    vx[i] = MathHelper.sin(ticks * 0.05f + phase[i]) * 0.012f * s;
                    vz[i] = MathHelper.cos(ticks * 0.04f + phase[i]) * 0.012f * s;
                    vy[i] = -0.035f * s * (0.7f + (phase[i] % 1f) * 0.6f);
                }
                case 2 -> { // fireflies: wander
                    vx[i] = MathHelper.clamp(vx[i] + (random.nextFloat() - 0.5f) * 0.006f * s, -0.03f * s, 0.03f * s);
                    vy[i] = MathHelper.clamp(vy[i] + (random.nextFloat() - 0.5f) * 0.004f * s, -0.015f * s, 0.015f * s);
                    vz[i] = MathHelper.clamp(vz[i] + (random.nextFloat() - 0.5f) * 0.006f * s, -0.03f * s, 0.03f * s);
                }
                case 4, 5 -> { // petals and leaves: slow fall, wide drifting sway
                    vx[i] = (MathHelper.sin(ticks * 0.03f + phase[i]) * 0.02f + 0.008f) * s;
                    vz[i] = MathHelper.cos(ticks * 0.025f + phase[i] * 1.3f) * 0.018f * s;
                    vy[i] = -0.02f * s * (0.7f + (phase[i] % 1f) * 0.6f);
                }
                case 3 -> { // stars: slow rise
                    vx[i] *= 0.98f;
                    vz[i] *= 0.98f;
                    vy[i] = 0.006f * s;
                }
                default -> { // dust: brownian drift
                    vx[i] = MathHelper.clamp(vx[i] + (random.nextFloat() - 0.5f) * 0.002f * s, -0.012f * s, 0.012f * s);
                    vy[i] = MathHelper.clamp(vy[i] + (random.nextFloat() - 0.5f) * 0.002f * s, -0.008f * s, 0.008f * s);
                    vz[i] = MathHelper.clamp(vz[i] + (random.nextFloat() - 0.5f) * 0.002f * s, -0.012f * s, 0.012f * s);
                }
            }
            x[i] += vx[i];
            y[i] += vy[i];
            z[i] += vz[i];
            double dx = x[i] - c.x;
            double dy = y[i] - c.y;
            double dz = z[i] - c.z;
            if (Math.abs(dx) > r || Math.abs(dz) > r || dy > r * 0.6 || dy < -r * 0.6) {
                spawn(i, c, r, m == 1 || m >= 4);
            }
        }
    }

    private void spawn(int i, Vec3d c, float r, boolean top) {
        MinecraftClient client = MinecraftClient.getInstance();
        for (int attempt = 0; attempt < 4; attempt++) {
            x[i] = c.x + (random.nextDouble() * 2 - 1) * r;
            z[i] = c.z + (random.nextDouble() * 2 - 1) * r;
            y[i] = top ? c.y + r * 0.55 : c.y + (random.nextDouble() * 2 - 1) * r * 0.55;
            pos.set(x[i], y[i], z[i]);
            if (client.world == null || client.world.getBlockState(pos).isAir()) {
                break;
            }
        }
        px[i] = x[i];
        py[i] = y[i];
        pz[i] = z[i];
        vx[i] = 0f;
        vy[i] = 0f;
        vz[i] = 0f;
        phase[i] = random.nextFloat() * 6.2831f;
    }

    private int baseColor(int i) {
        if (colorMode.index() == 0) {
            return switch (mode.index()) {
                case 1 -> 0xE6FFFFFF;
                case 2 -> 0xFFD6FF6B;
                case 3 -> 0xFFCFE3FF;
                case 4 -> 0xEEFF8FC4;
                case 5 -> 0xD936E8CC;
                default -> 0xCCF0CC7E;
            };
        }
        return ColorUtil.resolve(colorMode, color, phase[i] / 6.2831f);
    }

    /**
     * A flat petal or leaf that tumbles as it falls: a pointed diamond in a frame that spins about
     * two axes ({@code e1} and {@code e2} stay orthonormal), lit a little brighter at the tip.
     */
    private static void flake(WorldDraw draw, VertexConsumer vc, double x, double y, double z, float size,
                              float time, float phase, int color) {
        float th = time * (1.1f + phase * 0.2f) + phase * 3f;
        float ph = time * (0.8f + phase * 0.15f) + phase * 5f;
        float ct = MathHelper.cos(th);
        float st = MathHelper.sin(th);
        float cp = MathHelper.cos(ph);
        float sp = MathHelper.sin(ph);
        float e1x = ct * size * 0.55f;
        float e1z = st * size * 0.55f;
        float e2x = -st * sp * size;
        float e2y = cp * size;
        float e2z = ct * sp * size;
        int tip = ColorUtil.lerp(color, 0xFFFFFFFF, 0.35f) & 0x00FFFFFF | (color & 0xFF000000);
        draw.quad(vc, x + e2x, y + e2y, z + e2z, x + e1x, y, z + e1z, x - e2x * 0.7f, y - e2y * 0.7f, z - e2z * 0.7f,
                x - e1x, y, z - e1z, tip, color, color, color);
    }

    private void render(WorldDraw draw) {
        if (active == 0) {
            return;
        }
        int m = mode.index();
        if (m >= 4) {
            // Separate passes: each getBuffer call may flush the other custom layer's buffer.
            pass(draw, draw.color(), m, true);
            if (m == 5) {
                pass(draw, draw.glow(), m, false);
            }
        } else {
            pass(draw, draw.glow(), m, false);
        }
    }

    private void pass(WorldDraw draw, VertexConsumer vc, int m, boolean flakes) {
        float td = draw.tickDelta();
        float r = radius.get().floatValue();
        float s = size.get().floatValue();
        float time = (ticks + td) / 20f;
        for (int i = 0; i < active; i++) {
            double wx = MathHelper.lerp(td, px[i], x[i]);
            double wy = MathHelper.lerp(td, py[i], y[i]);
            double wz = MathHelper.lerp(td, pz[i], z[i]);
            double dx = wx - draw.cameraX();
            double dy = wy - draw.cameraY();
            double dz = wz - draw.cameraZ();
            float dist = (float) Math.sqrt(dx * dx + dz * dz + dy * dy);
            float edge = 1f - MathHelper.clamp((dist - r * 0.7f) / (r * 0.3f), 0f, 1f);
            float near = MathHelper.clamp((dist - 0.6f) / 0.8f, 0f, 1f);
            float pulse = switch (m) {
                case 2 -> 0.25f + 0.75f * Math.max(0f, MathHelper.sin(time * 2.2f + phase[i] * 3f));
                case 3 -> 0.55f + 0.45f * MathHelper.sin(time * 4f + phase[i] * 5f);
                default -> 1f;
            };
            int c = baseColor(i);
            int a = Math.round(ColorUtil.alpha(c) * edge * near * pulse);
            if (a < 3) {
                continue;
            }
            float sz = s * (m == 2 ? 1.6f : 1f) * (0.75f + (phase[i] % 1f) * 0.5f);
            if (flakes) {
                flake(draw, vc, wx, wy, wz, sz * 1.6f, time, phase[i], ColorUtil.withAlpha(c, a));
            } else if (m == 5) {
                draw.sprite(vc, wx, wy, wz, sz * 2.2f, ColorUtil.withAlpha(c, a / 4));
            } else {
                draw.sprite(vc, wx, wy, wz, sz, ColorUtil.withAlpha(c, a));
            }
        }
    }
}
