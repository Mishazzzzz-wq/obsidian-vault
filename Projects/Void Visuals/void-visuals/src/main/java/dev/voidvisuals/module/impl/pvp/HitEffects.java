package dev.voidvisuals.module.impl.pvp;

import com.google.gson.JsonPrimitive;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.render.world.GlowParticles;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * Purple "Void" hit effects: a ripple wave where your hit lands, a splash of glowing blobs and
 * sparks, stars thrown on critical hits, an afterglow pooled under the target, and a beam of
 * light on the final hit. Everything is drawn locally from your own attacks; the attack itself,
 * reach and hitboxes are untouched and nothing is sent to the server.
 */
public final class HitEffects extends Module {
    private static final String MODE_VOID = "Void";
    private static final int VOID_A = 0xFFB57BFF;
    private static final int VOID_B = 0xFF6A3CFF;
    private static final int CORE = 0xFFF3EAFF;
    private static final int MAX_FX = 96;

    private static final int RIPPLE = 0;
    private static final int STAR = 1;
    private static final int GROUND = 2;
    private static final int BEAM = 3;

    private final BooleanSetting ripple = addSetting(new BooleanSetting("Ripple", "A wave ring where every hit lands", true));
    private final BooleanSetting splash = addSetting(new BooleanSetting("Hit Splash", "Burst of glowing blobs and sparks on hit", true));
    private final BooleanSetting critStars = addSetting(new BooleanSetting("Crit Stars", "Critical hits throw stars", true));
    private final ModeSetting starsOn = addSetting(new ModeSetting("Stars On", "When stars are thrown", "Crits",
            List.of("Crits", "Every Hit")).visibleWhen(critStars::get));
    private final BooleanSetting afterglow = addSetting(new BooleanSetting("Afterglow", "Glow pooled under the target, with rising embers", true));
    private final BooleanSetting killBeam = addSetting(new BooleanSetting("Kill Beam", "Pillar of light and petals on the final hit", true));
    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Void is the purple gradient", MODE_VOID,
            List.of(MODE_VOID, ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW)));
    private final ColorSetting colorA = addSetting(new ColorSetting("Color A", "Bright color", VOID_A)
            .visibleWhen(() -> colorMode.get().equals(ColorUtil.MODE_CUSTOM)));
    private final ColorSetting colorB = addSetting(new ColorSetting("Color B", "Deep color", VOID_B)
            .visibleWhen(() -> colorMode.get().equals(ColorUtil.MODE_CUSTOM)));
    private final NumberSetting size = addSetting(new NumberSetting("Size", "Scale of every effect", 1.0, 0.5, 2, 0.05).suffix("x"));
    private final NumberSetting amount = addSetting(new NumberSetting("Amount", "Splash particles per hit", 26, 6, 48, 1)
            .visibleWhen(splash::get));
    private final ActionSetting voidConfig = addSetting(new ActionSetting("Void Config",
            "Purple look in one click: these effects, purple hit tint, Violet Storm sky and purple petals", "Apply", this::applyVoidConfig));

    /** Active effects, structure of arrays (no allocation per frame). */
    private final int[] kind = new int[MAX_FX];
    private final double[] fx = new double[MAX_FX];
    private final double[] fy = new double[MAX_FX];
    private final double[] fz = new double[MAX_FX];
    private final float[] nx = new float[MAX_FX];
    private final float[] nz = new float[MAX_FX];
    private final float[] vx = new float[MAX_FX];
    private final float[] vy = new float[MAX_FX];
    private final float[] vz = new float[MAX_FX];
    private final float[] age = new float[MAX_FX];
    private final float[] life = new float[MAX_FX];
    private final float[] scale = new float[MAX_FX];
    private final float[] spin = new float[MAX_FX];
    private int count;
    private int ticks;

    public HitEffects() {
        super("Hit Effects", "Void-style ripple, splash, crit stars, afterglow and kill beam", Category.PVP);
        VoidVisuals.events().subscribe(Events.Attack.class, e -> {
            if (isEnabled() && e.target != null) {
                onHit(e.target);
            }
        });
        VoidVisuals.events().subscribe(Events.Kill.class, e -> {
            if (isEnabled() && killBeam.get() && e.entity != null) {
                onKill(e.entity);
            }
        });
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled() && count > 0) {
                render(e.draw);
            }
        });
    }

    @Override
    protected void onDisable() {
        count = 0;
    }

    // ---- colors ----

    private int bright(float phase) {
        return switch (colorMode.get()) {
            case ColorUtil.MODE_THEME -> Theme.accent() | 0xFF000000;
            case ColorUtil.MODE_CUSTOM -> colorA.resolved() | 0xFF000000;
            case ColorUtil.MODE_RAINBOW -> ColorUtil.hsvToRgb(fract(ticks / 60f + phase), 0.6f, 1f) | 0xFF000000;
            default -> VOID_A;
        };
    }

    private int deep(float phase) {
        return switch (colorMode.get()) {
            case ColorUtil.MODE_THEME -> Theme.accentEnd() | 0xFF000000;
            case ColorUtil.MODE_CUSTOM -> colorB.resolved() | 0xFF000000;
            case ColorUtil.MODE_RAINBOW -> ColorUtil.hsvToRgb(fract(ticks / 60f + phase + 0.15f), 0.8f, 0.9f) | 0xFF000000;
            default -> VOID_B;
        };
    }

    // ---- spawning ----

    private void onHit(Entity target) {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null) {
            return;
        }
        // Where the hit lands: the look ray against the target's box, else its upper body.
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1f);
        Vec3d hit = target.getBoundingBox().expand(0.1).raycast(eye, eye.add(look.multiply(8.0)))
                .orElse(new Vec3d(target.getX(), target.getY() + target.getHeight() * 0.6, target.getZ()));
        float dx = (float) (target.getX() - player.getX());
        float dz = (float) (target.getZ() - player.getZ());
        float len = MathHelper.sqrt(dx * dx + dz * dz);
        if (len < 1e-4f) {
            dx = (float) look.x;
            dz = (float) look.z;
            len = Math.max(1e-4f, MathHelper.sqrt(dx * dx + dz * dz));
        }
        dx /= len;
        dz /= len;
        float s = size.get().floatValue();

        if (ripple.get()) {
            int i = add(RIPPLE, hit.x, hit.y, hit.z, 9f, s);
            nx[i] = dx;
            nz[i] = dz;
            int j = add(RIPPLE, hit.x, hit.y, hit.z, 12f, s * 0.7f);
            nx[j] = dx;
            nz[j] = dz;
            age[j] = -2f;
        }
        if (splash.get()) {
            int a = withAlpha(bright(0f), 235);
            int b = withAlpha(deep(0f), 220);
            // Central flash, then blobs pushed away from you, then fine sparks that fall.
            GlowParticles.spawn(hit.x, hit.y, hit.z, 0f, 0f, 0f, 6f, 1.5f * s, withAlpha(CORE, 235), 0f);
            GlowParticles.spawn(hit.x, hit.y, hit.z, 0f, 0f, 0f, 9f, 2.4f * s, withAlpha(bright(0f), 150), 0f);
            int n = amount.get().intValue();
            for (int k = 0; k < n; k++) {
                float th = (float) (Math.random() * Math.PI * 2);
                float sp = (0.14f + (float) Math.random() * 0.26f) * s;
                float ux = MathHelper.cos(th) * sp;
                float uy = MathHelper.sin(th) * sp * 0.8f + 0.04f;
                // Bias the spray away from the attacker, across the hit plane.
                float px = -dz * ux + dx * sp * 0.6f;
                float pz = dx * ux + dz * sp * 0.6f;
                boolean blob = k % 2 == 0;
                GlowParticles.spawn(hit.x, hit.y, hit.z, px, uy, pz, blob ? 12f : 18f,
                        (blob ? 0.2f + (float) Math.random() * 0.22f : 0.08f) * s, blob ? a : withAlpha(CORE, 230), blob ? 0.004f : 0.012f);
            }
        }
        if (critStars.get() && (starsOn.index() == 1 || isCrit(player))) {
            for (int k = 0; k < 7; k++) {
                int i = add(STAR, hit.x, hit.y, hit.z, 14f + (float) Math.random() * 8f, s * (0.7f + (float) Math.random() * 0.6f));
                float th = (float) (Math.random() * Math.PI * 2);
                float sp = 0.14f + (float) Math.random() * 0.12f;
                vx[i] = MathHelper.cos(th) * sp - dz * 0.02f;
                vy[i] = 0.12f + (float) Math.random() * 0.12f;
                vz[i] = MathHelper.sin(th) * sp + dx * 0.02f;
                spin[i] = (float) (Math.random() - 0.5) * 0.6f;
            }
        }
        if (afterglow.get()) {
            add(GROUND, target.getX(), target.getY() + 0.03, target.getZ(), 26f, s * Math.max(0.8f, target.getWidth() * 1.6f));
            for (int k = 0; k < 6; k++) {
                double ox = (Math.random() - 0.5) * target.getWidth();
                double oz = (Math.random() - 0.5) * target.getWidth();
                GlowParticles.spawn(target.getX() + ox, target.getY() + 0.1, target.getZ() + oz,
                        0f, 0.02f + (float) Math.random() * 0.03f, 0f, 24f + (float) Math.random() * 12f,
                        0.06f * s, withAlpha(bright(0.3f), 220), -0.004f);
            }
        }
    }

    private void onKill(Entity entity) {
        float s = size.get().floatValue();
        add(BEAM, entity.getX(), entity.getY(), entity.getZ(), 34f, s);
        add(GROUND, entity.getX(), entity.getY() + 0.03, entity.getZ(), 40f, s * 1.8f);
        int a = withAlpha(bright(0f), 230);
        int b = withAlpha(deep(0f), 230);
        for (int k = 0; k < 26; k++) {
            float th = (float) (Math.random() * Math.PI * 2);
            float r = 0.2f + (float) Math.random() * 0.5f;
            GlowParticles.spawn(entity.getX() + MathHelper.cos(th) * r, entity.getY() + Math.random() * 1.5,
                    entity.getZ() + MathHelper.sin(th) * r, -MathHelper.sin(th) * 0.05f, 0.05f + (float) Math.random() * 0.05f,
                    MathHelper.cos(th) * 0.05f, 30f + (float) Math.random() * 20f, (k % 2 == 0 ? 0.12f : 0.07f) * s,
                    k % 2 == 0 ? a : b, -0.003f);
        }
    }

    /** Vanilla's critical-hit rule, read before the attack resets the cooldown (purely for visuals). */
    private static boolean isCrit(ClientPlayerEntity p) {
        return p.getAttackCooldownProgress(0.5f) > 0.9f && p.fallDistance > 0.0 && !p.isOnGround() && !p.isClimbing()
                && !p.isTouchingWater() && !p.hasStatusEffect(StatusEffects.BLINDNESS) && !p.hasVehicle() && !p.isSprinting();
    }

    private int add(int type, double x, double y, double z, float lifeTicks, float sc) {
        int i;
        if (count < MAX_FX) {
            i = count++;
        } else {
            i = 0;
            for (int k = 1; k < count; k++) {
                if (age[k] / life[k] > age[i] / life[i]) {
                    i = k;
                }
            }
        }
        kind[i] = type;
        fx[i] = x;
        fy[i] = y;
        fz[i] = z;
        nx[i] = 1f;
        nz[i] = 0f;
        vx[i] = 0f;
        vy[i] = 0f;
        vz[i] = 0f;
        age[i] = 0f;
        life[i] = lifeTicks;
        scale[i] = sc;
        spin[i] = 0f;
        return i;
    }

    @Override
    public void onTick() {
        ticks++;
        for (int i = 0; i < count; i++) {
            age[i] += 1f;
            if (age[i] >= life[i]) {
                copy(--count, i);
                i--;
                continue;
            }
            if (kind[i] == STAR) {
                fx[i] += vx[i];
                fy[i] += vy[i];
                fz[i] += vz[i];
                vx[i] *= 0.86f;
                vz[i] *= 0.86f;
                vy[i] = vy[i] * 0.86f - 0.012f;
            }
        }
    }

    private void copy(int from, int to) {
        kind[to] = kind[from];
        fx[to] = fx[from];
        fy[to] = fy[from];
        fz[to] = fz[from];
        nx[to] = nx[from];
        nz[to] = nz[from];
        vx[to] = vx[from];
        vy[to] = vy[from];
        vz[to] = vz[from];
        age[to] = age[from];
        life[to] = life[from];
        scale[to] = scale[from];
        spin[to] = spin[from];
    }

    // ---- drawing ----

    private void render(WorldDraw draw) {
        float td = draw.tickDelta();
        VertexConsumer vc = draw.additive();
        int a = bright(0f);
        int b = deep(0f);
        for (int i = 0; i < count; i++) {
            float t = (age[i] + td) / life[i];
            if (t <= 0f) {
                continue;
            }
            t = Math.min(t, 1f);
            switch (kind[i]) {
                case RIPPLE -> ripple(draw, vc, i, t, a, b);
                case STAR -> star(draw, vc, i, t, td, a);
                case GROUND -> ground(draw, vc, i, t, a, b);
                default -> beam(draw, vc, i, t, a, b);
            }
        }
        // Soft halo behind each star, in the glow layer (a separate pass: switching layers flushes).
        VertexConsumer glow = null;
        for (int i = 0; i < count; i++) {
            if (kind[i] != STAR) {
                continue;
            }
            float t = Math.min(1f, (age[i] + td) / life[i]);
            float fade = t < 0.1f ? t / 0.1f : 1f - (t - 0.1f) / 0.9f;
            if (glow == null) {
                glow = draw.glow();
            }
            draw.sprite(glow, fx[i] + vx[i] * td, fy[i] + vy[i] * td, fz[i] + vz[i] * td, 0.22f * scale[i],
                    withAlpha(a, Math.round(170 * fade)));
        }
    }

    /** A ring in the plane facing the attacker that eases outward and thins as it fades. */
    private void ripple(WorldDraw draw, VertexConsumer vc, int i, float t, int a, int b) {
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float s = scale[i];
        float r = (0.2f + 1.4f * ease) * s;
        float w = (0.26f * (1f - t) + 0.04f) * s;
        float fade = (1f - t) * (1f - t);
        int mid = withAlpha(ColorUtil.lerp(CORE, a, Math.min(1f, t * 1.6f)), Math.round(255 * fade));
        int edge = withAlpha(b, 0);
        float ux = -nz[i];
        float uz = nx[i];
        int seg = 40;
        for (int k = 0; k < seg; k++) {
            float a0 = (float) (k * Math.PI * 2 / seg);
            float a1 = (float) ((k + 1) * Math.PI * 2 / seg);
            ringQuad(draw, vc, i, ux, uz, a0, a1, r - w, r, edge, mid);
            ringQuad(draw, vc, i, ux, uz, a0, a1, r, r + w, mid, edge);
        }
    }

    private void ringQuad(WorldDraw draw, VertexConsumer vc, int i, float ux, float uz, float a0, float a1,
                          float rIn, float rOut, int cIn, int cOut) {
        float c0 = MathHelper.cos(a0);
        float s0 = MathHelper.sin(a0);
        float c1 = MathHelper.cos(a1);
        float s1 = MathHelper.sin(a1);
        double x = fx[i];
        double y = fy[i];
        double z = fz[i];
        draw.quad(vc,
                x + ux * c0 * rIn, y + s0 * rIn, z + uz * c0 * rIn,
                x + ux * c0 * rOut, y + s0 * rOut, z + uz * c0 * rOut,
                x + ux * c1 * rOut, y + s1 * rOut, z + uz * c1 * rOut,
                x + ux * c1 * rIn, y + s1 * rIn, z + uz * c1 * rIn,
                cIn, cOut, cOut, cIn);
    }

    /** A spinning four-point star facing the camera, white at the heart. */
    private void star(WorldDraw draw, VertexConsumer vc, int i, float t, float td, int a) {
        double x = fx[i] + vx[i] * td;
        double y = fy[i] + vy[i] * td;
        double z = fz[i] + vz[i] * td;
        float fade = t < 0.1f ? t / 0.1f : 1f - (t - 0.1f) / 0.9f;
        float twinkle = 0.75f + 0.25f * MathHelper.sin((ticks + td) * 1.3f + i);
        float r = 0.27f * scale[i] * (1f - t * 0.3f);
        float inner = r * 0.28f;
        float rot = (age[i] + td) * spin[i];
        int heart = withAlpha(CORE, Math.round(255 * fade * twinkle));
        int tip = withAlpha(a, 0);
        for (int k = 0; k < 4; k++) {
            float ang = rot + k * MathHelper.HALF_PI;
            float tipX = MathHelper.cos(ang) * r;
            float tipY = MathHelper.sin(ang) * r;
            float lX = MathHelper.cos(ang - 0.785f) * inner;
            float lY = MathHelper.sin(ang - 0.785f) * inner;
            float rX = MathHelper.cos(ang + 0.785f) * inner;
            float rY = MathHelper.sin(ang + 0.785f) * inner;
            int armMid = withAlpha(a, Math.round(230 * fade));
            draw.quad(vc,
                    x, y, z,
                    x + right(0, lX, lY), y + right(1, lX, lY), z + right(2, lX, lY),
                    x + right(0, tipX, tipY), y + right(1, tipX, tipY), z + right(2, tipX, tipY),
                    x + right(0, rX, rY), y + right(1, rX, rY), z + right(2, rX, rY),
                    heart, armMid, tip, armMid);
        }
    }

    /** Camera-plane offset: component {@code axis} of RIGHT * u + UP * v. */
    private static double right(int axis, float u, float v) {
        return switch (axis) {
            case 0 -> FrameState.RIGHT.x * u + FrameState.UP.x * v;
            case 1 -> FrameState.RIGHT.y * u + FrameState.UP.y * v;
            default -> FrameState.RIGHT.z * u + FrameState.UP.z * v;
        };
    }

    /** A soft disk of light on the ground that blooms out and fades. */
    private void ground(WorldDraw draw, VertexConsumer vc, int i, float t, int a, int b) {
        float grow = 1f - (1f - Math.min(1f, t * 3f)) * (1f - Math.min(1f, t * 3f));
        float r = (0.6f + 0.6f * grow) * scale[i];
        float fade = t < 0.15f ? t / 0.15f : (1f - t) / 0.85f;
        int center = withAlpha(ColorUtil.lerp(a, CORE, 0.3f), Math.round(225 * fade));
        int edge = withAlpha(b, 0);
        draw.ring(vc, fx[i], fy[i], fz[i], r * 0.5f, r, center, edge, 32);
        draw.ring(vc, fx[i], fy[i] + 0.002, fz[i], r * 0.92f, r * 0.12f, withAlpha(a, Math.round(150 * fade)), edge, 40);
    }

    /** A tall pillar of light that faces the camera around its vertical axis. */
    private void beam(WorldDraw draw, VertexConsumer vc, int i, float t, int a, int b) {
        float in = Math.min(1f, t * 8f);
        float fade = in * (1f - t) * (1f - t * 0.3f);
        float h = 14f * scale[i] * (0.6f + 0.4f * in);
        double dx = fx[i] - draw.cameraX();
        double dz = fz[i] - draw.cameraZ();
        double d = Math.max(1e-4, Math.sqrt(dx * dx + dz * dz));
        float px = (float) (-dz / d);
        float pz = (float) (dx / d);
        pillar(draw, vc, i, px, pz, 0.85f * scale[i], h, withAlpha(b, Math.round(150 * fade)));
        pillar(draw, vc, i, px, pz, 0.3f * scale[i], h * 0.9f, withAlpha(a, Math.round(220 * fade)));
        pillar(draw, vc, i, px, pz, 0.07f * scale[i], h * 0.8f, withAlpha(CORE, Math.round(255 * fade)));
    }

    private void pillar(WorldDraw draw, VertexConsumer vc, int i, float px, float pz, float halfW, float h, int color) {
        int clear = withAlpha(color, 0);
        double x = fx[i];
        double y = fy[i];
        double z = fz[i];
        // Two halves so the edges fade to nothing; the top fades out too.
        draw.quad(vc, x - px * halfW, y, z - pz * halfW, x, y, z, x, y + h, z, x - px * halfW, y + h, z - pz * halfW,
                clear, color, clear, clear);
        draw.quad(vc, x, y, z, x + px * halfW, y, z + pz * halfW, x + px * halfW, y + h, z + pz * halfW, x, y + h, z,
                color, clear, clear, clear);
    }

    // ---- Void Config ----

    /** Turns this module, Hit Color, Custom Sky and Ambient Particles on with the purple Void look. */
    private void applyVoidConfig() {
        colorMode.set(MODE_VOID);
        for (Setting<?> s : List.of(ripple, splash, critStars, afterglow, killBeam)) {
            ((BooleanSetting) s).set(true);
        }
        setEnabled(true);
        set("Hit Color", "Color Mode", ColorUtil.MODE_CUSTOM);
        set("Hit Color", "Color", "#FFA56BFF");
        set("Hit Color", "Intensity", 0.75);
        set("Custom Sky", "Clouds", false);
        set("Custom Sky", "Preset", "Violet Storm");
        set("Ambient Particles", "Mode", "Petals");
        set("Ambient Particles", "Color Mode", ColorUtil.MODE_CUSTOM);
        set("Ambient Particles", "Color", "#EEC9A4FF");
        Notifications.push("Void Config applied");
    }

    private static void set(String moduleName, String settingName, Object value) {
        if (VoidVisuals.modules() == null) {
            return;
        }
        VoidVisuals.modules().byName(moduleName).ifPresent(m -> {
            m.setEnabled(true);
            List<Setting<?>> settings = new ArrayList<>(m.settings());
            for (Setting<?> s : settings) {
                if (!s.name().equalsIgnoreCase(settingName)) {
                    continue;
                }
                if (s instanceof ActionSetting action) {
                    action.set(Math.max(0, action.options().indexOf(String.valueOf(value))));
                    action.run();
                } else if (value instanceof Boolean bool) {
                    s.fromJson(new JsonPrimitive(bool));
                } else if (value instanceof Number num) {
                    s.fromJson(new JsonPrimitive(num));
                } else {
                    s.fromJson(new JsonPrimitive(String.valueOf(value)));
                }
            }
        });
    }

    private static int withAlpha(int c, int alpha) {
        return ColorUtil.withAlpha(c, MathHelper.clamp(alpha, 0, 255));
    }

    private static float fract(float v) {
        return v - (float) Math.floor(v);
    }
}
