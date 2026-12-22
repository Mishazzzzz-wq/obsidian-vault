package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.CameraShake;
import dev.voidvisuals.render.world.ShockwaveStyle;
import dev.voidvisuals.render.world.Shockwaves;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;

import java.util.List;

/**
 * Expanding rings, disks or spheres on hits, kills, landings, totem pops, explosions or a key.
 * Entirely cosmetic: waves are drawn locally, depth-tested, and nothing is sent to the server.
 */
public final class Shockwave extends Module {
    private static final List<String> SHAPES = List.of("Ring", "Disk", "Sphere", "Double Ring");
    private static final String MODE_GRADIENT = "Gradient";

    private final BooleanSetting onHit = addSetting(new BooleanSetting("On Hit", "Small wave on the entity you hit", true));
    private final BooleanSetting onKill = addSetting(new BooleanSetting("On Kill", "Big wave where your target dies", true));
    private final BooleanSetting onLanding = addSetting(new BooleanSetting("On Landing", "Wave under you after a fall", false));
    private final BooleanSetting onTotem = addSetting(new BooleanSetting("On Totem", "Wave when a totem pops", true));
    private final BooleanSetting onExplosion = addSetting(new BooleanSetting("On Explosion", "Wave on crystal / TNT cart explosions", true));
    private final KeybindSetting key = addSetting(new KeybindSetting("Keybind", "Press to send a wave from your feet", KeybindSetting.UNBOUND));
    private final ModeSetting shape = addSetting(new ModeSetting("Shape", "Wave shape", "Ring", SHAPES));
    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Gradient uses the two colors below",
            MODE_GRADIENT, List.of(MODE_GRADIENT, ColorUtil.MODE_THEME, ColorUtil.MODE_RAINBOW)));
    private final ColorSetting startColor = addSetting(new ColorSetting("Start Color", "Color at the start", 0xFFFFF3D6)
            .visibleWhen(() -> colorMode.get().equals(MODE_GRADIENT)));
    private final ColorSetting endColor = addSetting(new ColorSetting("End Color", "Color as it fades", 0xFFE8BE5A)
            .visibleWhen(() -> colorMode.get().equals(MODE_GRADIENT)));
    private final NumberSetting radius = addSetting(new NumberSetting("Radius", "Final size", 4, 1, 12, 0.1).suffix(" blocks"));
    private final NumberSetting speed = addSetting(new NumberSetting("Speed", "Expansion speed", 9, 2, 30, 0.5).suffix(" b/s"));
    private final NumberSetting thickness = addSetting(new NumberSetting("Thickness", "Band width", 0.35, 0.05, 1.5, 0.05));
    private final NumberSetting fadeCurve = addSetting(new NumberSetting("Fade Curve", "Higher fades out sooner", 1.6, 0.5, 4, 0.1));
    private final BooleanSetting glow = addSetting(new BooleanSetting("Glow", "Additive glow pass", true));
    private final BooleanSetting followGround = addSetting(new BooleanSetting("Follow Ground", "Hug the terrain", true));
    private final BooleanSetting ripple = addSetting(new BooleanSetting("Distortion Ripple", "Screen-space heat ripple", false));
    private final NumberSetting rippleStrength = addSetting(new NumberSetting("Ripple Strength", "Distortion amount", 0.5, 0.1, 1.5, 0.05)
            .visibleWhen(ripple::get));
    private final BooleanSetting shake = addSetting(new BooleanSetting("Camera Shake", "Shake the view on big waves", false));
    private final NumberSetting shakeStrength = addSetting(new NumberSetting("Shake Strength", "How hard", 0.5, 0.1, 1.5, 0.05)
            .visibleWhen(shake::get));
    private final BooleanSetting footsteps = addSetting(new BooleanSetting("Footsteps", "Tiny ripples where you step", false));

    private final ShockwaveStyle style = new ShockwaveStyle();
    private double lastStepX;
    private double lastStepZ;
    private boolean stepInit;

    public Shockwave() {
        super("Shockwave", "Expanding waves on hits, kills, landings and more", Category.VISUALS);
        VoidVisuals.events().subscribe(Events.Attack.class, e -> {
            if (isEnabled() && onHit.get() && e.target != null) {
                atEntity(e.target, 0.45f, 0f);
            }
        });
        VoidVisuals.events().subscribe(Events.Kill.class, e -> {
            if (isEnabled() && onKill.get() && e.entity != null) {
                atEntity(e.entity, 1f, 0.35f);
            }
        });
        VoidVisuals.events().subscribe(Events.Land.class, e -> {
            if (isEnabled() && onLanding.get()) {
                ClientPlayerEntity p = MinecraftClient.getInstance().player;
                if (p != null) {
                    float s = Math.min(1.6f, 0.35f + e.fallDistance / 12f);
                    spawnAt(p.getX(), p.getY() + 0.05, p.getZ(), s);
                    addShake(Math.min(0.6f, e.fallDistance / 20f));
                }
            }
        });
        VoidVisuals.events().subscribe(Events.TotemPop.class, e -> {
            if (isEnabled() && onTotem.get() && e.entity != null) {
                atEntity(e.entity, 0.8f, 0.2f);
            }
        });
        VoidVisuals.events().subscribe(Events.Explosion.class, e -> {
            if (isEnabled() && onExplosion.get() && e.source != Events.Explosion.Source.OTHER) {
                float s = Math.max(0.6f, e.radius / 4f);
                spawnAt(e.x, e.y, e.z, s);
                ClientPlayerEntity p = MinecraftClient.getInstance().player;
                if (p != null) {
                    double d = Math.sqrt(p.squaredDistanceTo(e.x, e.y, e.z));
                    addShake((float) Math.max(0, 0.7 - d / 24.0));
                }
            }
        });
    }

    private void atEntity(Entity entity, float scale, float shakeAmount) {
        spawnAt(entity.getX(), entity.getY() + 0.05, entity.getZ(), scale);
        addShake(shakeAmount);
    }

    private void addShake(float amount) {
        if (shake.get() && amount > 0f) {
            CameraShake.add(amount);
        }
    }

    /** Camera shake strength for {@link CameraShake#apply}; 0 when shake is off. */
    public float shakeStrength() {
        return isEnabled() && shake.get() ? shakeStrength.get().floatValue() : 0f;
    }

    public boolean rippleEnabled() {
        return isEnabled() && ripple.get();
    }

    /** The current settings as a style snapshot (reused instance; copy it if you keep it). */
    public ShockwaveStyle style() {
        style.shape = SHAPES.indexOf(shape.get());
        switch (colorMode.get()) {
            case ColorUtil.MODE_THEME -> {
                int accent = ColorUtil.themeAccent();
                style.colorStart = ColorUtil.lerp(0xFFFFFFFF, accent | 0xFF000000, 0.35f);
                style.colorEnd = accent | 0xFF000000;
                style.rainbow = false;
            }
            case ColorUtil.MODE_RAINBOW -> {
                style.colorStart = 0xFFFFFFFF;
                style.colorEnd = 0xFFFFFFFF;
                style.rainbow = true;
            }
            default -> {
                style.colorStart = startColor.get();
                style.colorEnd = endColor.get();
                style.rainbow = false;
            }
        }
        style.radius = radius.get().floatValue();
        style.speed = speed.get().floatValue();
        style.thickness = thickness.get().floatValue();
        style.fadeCurve = fadeCurve.get().floatValue();
        style.glow = glow.get();
        style.followGround = followGround.get();
        style.ripple = ripple.get() ? rippleStrength.get().floatValue() : 0f;
        return style;
    }

    /** Spawns a wave with this module's style, scaled by {@code scale} (1 = configured radius). */
    public void spawnAt(double x, double y, double z, float scale) {
        Shockwaves.spawn(x, y, z, scale, style());
    }

    @Override
    public void onKeyPressed(int keyCode) {
        if (key.isBound() && keyCode == key.get()) {
            ClientPlayerEntity p = MinecraftClient.getInstance().player;
            if (p != null) {
                spawnAt(p.getX(), p.getY() + 0.05, p.getZ(), 1f);
                addShake(0.25f);
            }
        }
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null || !footsteps.get()) {
            stepInit = false;
            return;
        }
        if (!stepInit) {
            lastStepX = p.getX();
            lastStepZ = p.getZ();
            stepInit = true;
            return;
        }
        double dx = p.getX() - lastStepX;
        double dz = p.getZ() - lastStepZ;
        double d2 = dx * dx + dz * dz;
        if (d2 > 64) {
            // Teleported or respawned: restart the stride without a ripple.
            lastStepX = p.getX();
            lastStepZ = p.getZ();
            return;
        }
        if (p.isOnGround() && d2 > 2.2 * 2.2) {
            if (!p.isSneaking()) {
                ShockwaveStyle s = style();
                s.radius = 1.2f;
                s.thickness = 0.08f;
                s.ripple = 0f;
                Shockwaves.spawn(p.getX(), p.getY() + 0.02, p.getZ(), 1f, s);
            }
            lastStepX = p.getX();
            lastStepZ = p.getZ();
        }
    }

    /** True when this module already reacts to crystal / cart explosions. */
    public boolean handlesExplosions() {
        return isEnabled() && onExplosion.get();
    }

    @Override
    protected void onDisable() {
        Shockwaves.clear();
    }
}
