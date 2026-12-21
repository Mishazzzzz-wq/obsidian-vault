package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.ParticleFilter;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.TotemParticle;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.ThreadLocalRandom;

/** Particle reducers (crystal / cart blasts) and totem particle tint. Client-side particles only. */
@Mixin(ParticleManager.class)
public abstract class ParticleManagerMixin {
    @org.spongepowered.asm.mixin.Unique
    private static final String ADD = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;";

    @Inject(method = ADD, at = @At("HEAD"), cancellable = true)
    private void vv$filter(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
                           CallbackInfoReturnable<Particle> cir) {
        if (ParticleFilter.drop(effect, x, y, z)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = ADD, at = @At("RETURN"))
    private void vv$tint(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
                         CallbackInfoReturnable<Particle> cir) {
        if (cir.getReturnValue() instanceof TotemParticle totem) {
            int color = Modules.TOTEM_POPS.particleColor();
            if (color != -1) {
                float shade = 0.75f + ThreadLocalRandom.current().nextFloat() * 0.25f;
                totem.setColor(((color >> 16) & 0xFF) / 255f * shade, ((color >> 8) & 0xFF) / 255f * shade, (color & 0xFF) / 255f * shade);
            }
        }
    }
}
