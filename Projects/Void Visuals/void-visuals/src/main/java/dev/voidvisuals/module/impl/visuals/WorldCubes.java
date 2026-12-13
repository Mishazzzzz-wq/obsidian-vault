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
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Random;

/**
 * Small glowing cubes that float and spin around you, and/or fireflies that hover just above the
 * ground. Decoration only, drawn locally and depth-tested.
 */
public final class WorldCubes extends Module {
    private static final int MAX = 80;
    private static final List<String> COLOR_MODES = List.of(ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW);

    private final ModeSetting mode = addSetting(new ModeSetting("Mode", "What to spawn", "Both", List.of("Cubes", "Fireflies", "Both")));
    private final NumberSetting amount = addSetting(new NumberSetting("Amount", "How many", 24, 4, MAX, 1));
    private final NumberSetting radius = addSetting(new NumberSetting("Radius", "Area around you", 10, 4, 24, 1).suffix(" blocks"));
    private final NumberSetting cubeSize = addSetting(new NumberSetting("Cube Size", "Cube edge length", 0.18, 0.05, 0.5, 0.01)
            .visibleWhen(() -> !mode.get().equals("Fireflies")));
    private final NumberSetting spin = addSetting(new NumberSetting("Spin Speed", "Cube rotation speed", 1, 0, 3, 0.1).suffix("x")
            .visibleWhen(() -> !mode.get().equals("Fireflies")));
    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Color source", ColorUtil.MODE_THEME, COLOR_MODES));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Custom color", 0xB3A8FFE0)
            .visibleWhen(() -> colorMode.get().equals(ColorUtil.MODE_CUSTOM)));
    private final BooleanSetting glow = addSetting(new BooleanSetting("Glow", "Soft glow around each one", true));

    private final double[] x = new double[MAX];
    private final double[] y = new double[MAX];
    private final double[] z = new double[MAX];
    private final double[] px = new double[MAX];
    private final double[] py = new double[MAX];
    private final double[] pz = new double[MAX];
    private final float[] vx = new float[MAX];
    private final float[] vz = new float[MAX];
    private final float[] seed = new float[MAX];
    private final boolean[] firefly = new boolean[MAX];
    private final Random random = new Random();
    private final BlockPos.Mutable pos = new BlockPos.Mutable();
    private int active;
    private int ticks;

    public WorldCubes() {
        super("World Cubes", "Floating glowing cubes and fireflies", Category.VISUALS);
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
        if (setting == mode) {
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
        Vec3d c = client.player.getEntityPos();
        float r = radius.get().floatValue();
        int target = amount.get().intValue();
        while (active < target) {
            spawn(client.world, active++, c, r);
        }
        active = Math.min(active, target);
        for (int i = 0; i < active; i++) {
            px[i] = x[i];
            py[i] = y[i];
            pz[i] = z[i];
            if (firefly[i]) {
                vx[i] = MathHelper.clamp(vx[i] + (random.nextFloat() - 0.5f) * 0.008f, -0.04f, 0.04f);
                vz[i] = MathHelper.clamp(vz[i] + (random.nextFloat() - 0.5f) * 0.008f, -0.04f, 0.04f);
                x[i] += vx[i];
                z[i] += vz[i];
                double ground = ground(client.world, x[i], y[i], z[i]);
                double target2 = ground + 0.6 + 0.5 * MathHelper.sin(ticks * 0.05f + seed[i] * 10f);
                y[i] += (target2 - y[i]) * 0.05;
            } else {
                x[i] += vx[i];
                z[i] += vz[i];
                y[i] += MathHelper.sin(ticks * 0.04f + seed[i] * 10f) * 0.004;
            }
            double dx = x[i] - c.x;
            double dz = z[i] - c.z;
            if (dx * dx + dz * dz > r * r || Math.abs(y[i] - c.y) > r) {
                spawn(client.world, i, c, r);
            }
        }
    }

    private void spawn(ClientWorld world, int i, Vec3d c, float r) {
        String m = mode.get();
        firefly[i] = m.equals("Fireflies") || (m.equals("Both") && random.nextBoolean());
        double a = random.nextDouble() * Math.PI * 2;
        double d = Math.sqrt(random.nextDouble()) * r;
        x[i] = c.x + Math.cos(a) * d;
        z[i] = c.z + Math.sin(a) * d;
        y[i] = firefly[i] ? ground(world, x[i], c.y, z[i]) + 0.8 : c.y + 0.5 + random.nextDouble() * 3.5;
        px[i] = x[i];
        py[i] = y[i];
        pz[i] = z[i];
        vx[i] = (random.nextFloat() - 0.5f) * 0.01f;
        vz[i] = (random.nextFloat() - 0.5f) * 0.01f;
        seed[i] = random.nextFloat();
    }

    /** Top of the first solid block at or below y + 2 (searching 8 blocks). */
    private double ground(ClientWorld world, double wx, double wy, double wz) {
        int bx = MathHelper.floor(wx);
        int bz = MathHelper.floor(wz);
        int top = MathHelper.floor(wy + 2);
        for (int by = top; by > top - 8; by--) {
            pos.set(bx, by, bz);
            BlockState state = world.getBlockState(pos);
            if (!state.isAir() && !state.getCollisionShape(world, pos).isEmpty()) {
                return by + 1.0;
            }
        }
        return wy;
    }

    private void render(WorldDraw draw) {
        if (active == 0) {
            return;
        }
        float td = draw.tickDelta();
        float time = (ticks + td) / 20f;
        float size = cubeSize.get().floatValue();
        VertexConsumer vc = draw.color();
        for (int i = 0; i < active; i++) {
            if (firefly[i]) {
                continue;
            }
            double wx = MathHelper.lerp(td, px[i], x[i]);
            double wy = MathHelper.lerp(td, py[i], y[i]);
            double wz = MathHelper.lerp(td, pz[i], z[i]);
            float t = time * spin.get().floatValue() + seed[i] * 10f;
            draw.cube(vc, wx, wy, wz, size * 0.5f, t, t * 0.7f, ColorUtil.resolve(colorMode, color, seed[i]));
        }
        VertexConsumer g = draw.glow();
        for (int i = 0; i < active; i++) {
            double wx = MathHelper.lerp(td, px[i], x[i]);
            double wy = MathHelper.lerp(td, py[i], y[i]);
            double wz = MathHelper.lerp(td, pz[i], z[i]);
            int c = ColorUtil.resolve(colorMode, color, seed[i]);
            if (firefly[i]) {
                float blink = 0.3f + 0.7f * Math.max(0f, MathHelper.sin(time * 2.4f + seed[i] * 20f));
                draw.sprite(g, wx, wy, wz, 0.12f, ColorUtil.withAlpha(c, Math.round(230 * blink)));
            } else if (glow.get()) {
                draw.sprite(g, wx, wy, wz, size * 2.2f, ColorUtil.withAlpha(c, 90));
            }
        }
    }
}
