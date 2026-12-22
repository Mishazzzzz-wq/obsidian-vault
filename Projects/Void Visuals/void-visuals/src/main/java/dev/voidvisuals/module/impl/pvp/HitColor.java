package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.mixin.OverlayTextureAccessor;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.GlowParticles;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;

import java.util.List;

/**
 * Recolors the red "hurt" flash every entity shows when damaged, and adds a small particle burst
 * where you hit. The flash still only appears when the server says the entity was hurt.
 */
public final class HitColor extends Module {
    /** Vanilla's hurt overlay color (ARGB 0xB3FF0000). */
    private static final int VANILLA = 0xB3FF0000;

    private final ModeSetting colorMode = addSetting(new ModeSetting("Color Mode", "Tint source", ColorUtil.MODE_CUSTOM,
            List.of(ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW)));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Hurt tint", 0xFF8B7CFF));
    private final NumberSetting intensity = addSetting(new NumberSetting("Intensity", "Tint strength", 0.7, 0.1, 1, 0.05));
    private final BooleanSetting particles = addSetting(new BooleanSetting("Hit Particles", "Burst of glowing sparks on hit", true));
    private final NumberSetting amount = addSetting(new NumberSetting("Particle Amount", "Sparks per hit", 14, 4, 40, 1)
            .visibleWhen(particles::get));

    private int applied = VANILLA;

    public HitColor() {
        super("Hit Color", "Custom hurt tint and hit particles", Category.PVP, true);
        VoidVisuals.events().subscribe(Events.Attack.class, e -> {
            if (isEnabled() && particles.get() && e.target != null) {
                Entity t = e.target;
                GlowParticles.burst(t.getX(), t.getY() + t.getHeight() * 0.6, t.getZ(), amount.get().intValue(),
                        0.18f, 14f, 0.07f, ColorUtil.withAlpha(current(), 230), 0.01f);
            }
        });
    }

    private int current() {
        int c = ColorUtil.resolve(colorMode, color, 0f);
        return ColorUtil.withAlpha(c, Math.round(255 * intensity.get().floatValue()));
    }

    @Override
    protected void onEnable() {
        upload(current());
    }

    @Override
    protected void onDisable() {
        upload(VANILLA);
    }

    @Override
    public void onTick() {
        int c = current();
        if (c != applied) {
            upload(c);
        }
    }

    @Override
    public void onSettingsLoaded() {
        if (isEnabled()) {
            upload(current());
        }
    }

    private void upload(int argb) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.gameRenderer == null) {
            return;
        }
        NativeImageBackedTexture texture = ((OverlayTextureAccessor) client.gameRenderer.getOverlayTexture()).vv$getTexture();
        NativeImage image = texture.getImage();
        if (image == null) {
            return;
        }
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) {
                image.setColorArgb(x, y, argb);
            }
        }
        texture.upload();
        applied = argb;
    }
}
