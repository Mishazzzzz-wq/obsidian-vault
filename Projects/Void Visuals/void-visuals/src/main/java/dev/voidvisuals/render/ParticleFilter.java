package dev.voidvisuals.render;

import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.util.RecentExplosions;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.particle.ParticleTypes;

import java.util.concurrent.ThreadLocalRandom;

/** Thins out blast and smoke particles from crystal and TNT-cart explosions (client-side only). */
public final class ParticleFilter {
    private ParticleFilter() {
    }

    public static boolean drop(ParticleEffect effect, double x, double y, double z) {
        ParticleType<?> type = effect.getType();
        if (type != ParticleTypes.EXPLOSION && type != ParticleTypes.EXPLOSION_EMITTER && type != ParticleTypes.POOF
                && type != ParticleTypes.SMOKE && type != ParticleTypes.LARGE_SMOKE) {
            return false;
        }
        Events.Explosion.Source source = RecentExplosions.sourceAt(x, y, z);
        float keep;
        if (source == Events.Explosion.Source.END_CRYSTAL) {
            keep = Modules.CRYSTAL_VISUALS.particleKeep();
        } else if (source == Events.Explosion.Source.TNT_MINECART) {
            keep = Modules.CART_VISUALS.smokeKeep();
        } else {
            return false;
        }
        return keep < 1f && ThreadLocalRandom.current().nextFloat() >= keep;
    }
}
