package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

import java.util.List;

/**
 * Totem pop polish: a smaller floating totem, tinted pop particles, a fading marker ring and a
 * pop counter above players. Everything is drawn depth-tested from packets the client already gets.
 */
public final class TotemPopVisuals extends Module {
    private static final long MARKER_MS = 1800L;
    private static final long COUNTER_MS = 8000L;

    private final BooleanSetting smallTotem = addSetting(new BooleanSetting("Small Totem", "Shrink the floating totem animation", true));
    private final NumberSetting totemScale = addSetting(new NumberSetting("Totem Scale", "Floating totem size", 0.45, 0.15, 1, 0.05)
            .suffix("x").visibleWhen(smallTotem::get));
    private final BooleanSetting tint = addSetting(new BooleanSetting("Tint Particles", "Recolor totem particles", true));
    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Color source", ColorUtil.MODE_THEME,
            List.of(ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW)));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Custom color", 0xFFFFD34D)
            .visibleWhen(() -> colorMode.get().equals(ColorUtil.MODE_CUSTOM)));
    private final BooleanSetting marker = addSetting(new BooleanSetting("Marker Ring", "Fading ring under whoever popped", true));
    private final BooleanSetting counter = addSetting(new BooleanSetting("Pop Counter", "Show how many totems a player popped", true));
    private final BooleanSetting notify = addSetting(new BooleanSetting("Notify", "Small notification on each pop", false));

    private final Int2ObjectOpenHashMap<Pop> pops = new Int2ObjectOpenHashMap<>();
    private ClientWorld lastWorld;

    private static final class Pop {
        int count;
        long lastAt;
    }

    public TotemPopVisuals() {
        super("Totem Pop Visuals", "Small totem, tinted particles, marker and pop counter", Category.PVP, true);
        VoidVisuals.events().subscribe(Events.TotemPop.class, e -> {
            if (isEnabled() && e.entity != null) {
                onPop(e.entity);
            }
        });
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    private void onPop(Entity entity) {
        Pop pop = pops.computeIfAbsent(entity.getId(), id -> new Pop());
        pop.count++;
        pop.lastAt = System.currentTimeMillis();
        if (notify.get() && entity instanceof PlayerEntity player) {
            Notifications.push(player.getName().getString() + " popped " + pop.count + (pop.count == 1 ? " totem" : " totems"));
        }
    }

    /** Scale for the floating totem item animation (1 = vanilla). */
    public float floatingScale() {
        return isEnabled() && smallTotem.get() ? totemScale.get().floatValue() : 1f;
    }

    /** Totem particle color as 0xRRGGBB, or -1 to leave vanilla colors. */
    public int particleColor() {
        if (!isEnabled() || !tint.get()) {
            return -1;
        }
        return ColorUtil.resolve(colorMode, color, (float) Math.random() * 0.3f) & 0xFFFFFF;
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != lastWorld) {
            pops.clear();
            lastWorld = client.world;
        }
        if (client.world == null) {
            return;
        }
        // Forget players that died or left; counts restart with a new life.
        pops.int2ObjectEntrySet().removeIf(entry -> {
            Entity entity = client.world.getEntityById(entry.getIntKey());
            return entity == null || (entity instanceof LivingEntity living && living.isDead());
        });
    }

    @Override
    protected void onDisable() {
        pops.clear();
    }

    private void render(WorldDraw draw) {
        if (pops.isEmpty()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) {
            return;
        }
        long now = System.currentTimeMillis();
        float td = draw.tickDelta();
        for (Int2ObjectOpenHashMap.Entry<Pop> entry : pops.int2ObjectEntrySet()) {
            Entity entity = client.world.getEntityById(entry.getIntKey());
            if (entity == null) {
                continue;
            }
            Pop pop = entry.getValue();
            long age = now - pop.lastAt;
            double x = MathHelper.lerp(td, entity.lastRenderX, entity.getX());
            double y = MathHelper.lerp(td, entity.lastRenderY, entity.getY());
            double z = MathHelper.lerp(td, entity.lastRenderZ, entity.getZ());
            int c = ColorUtil.resolve(colorMode, color, 0f) | 0xFF000000;
            if (marker.get() && age < MARKER_MS) {
                float t = age / (float) MARKER_MS;
                float r = 0.6f + t * 0.5f;
                float a = (1f - t) * (1f - t);
                draw.ring(draw.color(), x, y + 0.03, z, r, 0.12f, ColorUtil.fade(c, 0.15f * a), ColorUtil.fade(c, 0.9f * a), 40);
            }
            if (counter.get() && entity instanceof PlayerEntity && entity != client.player && age < COUNTER_MS) {
                float a = age < COUNTER_MS - 1000 ? 1f : (COUNTER_MS - age) / 1000f;
                draw.text("-" + pop.count, x, y + entity.getHeight() + 0.75, z, 1.4f,
                        ColorUtil.fade(c, a), ColorUtil.withAlpha(0x000000, Math.round(110 * a)));
            }
        }
    }
}
