package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.voidvisuals.module.Modules;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.ThreadLocalRandom;

/** Thins the fuse smoke of primed TNT carts on the client. */
@Mixin(TntMinecartEntity.class)
public abstract class TntMinecartEntityMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/World;addParticleClient(Lnet/minecraft/particle/ParticleEffect;DDDDDD)V"))
    private void vv$fuseSmoke(World world, ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz,
                              Operation<Void> original) {
        if (world.isClient()) {
            float keep = Modules.CART_VISUALS.smokeKeep();
            if (keep < 1f && ThreadLocalRandom.current().nextFloat() >= keep) {
                return;
            }
        }
        original.call(world, effect, x, y, z, vx, vy, vz);
    }
}
