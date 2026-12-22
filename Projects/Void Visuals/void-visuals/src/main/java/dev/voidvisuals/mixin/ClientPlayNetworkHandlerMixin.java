package dev.voidvisuals.mixin;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.util.RecentExplosions;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reads (never sends) packets to drive totem pop and explosion visuals. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Shadow
    private ClientWorld world;

    @Unique
    private Events.Explosion.Source vv$lastSource = Events.Explosion.Source.OTHER;

    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void vv$entityStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
        if (packet.getStatus() != 35 || world == null) {
            return;
        }
        Entity entity = packet.getEntity(world);
        if (entity != null) {
            Events.TotemPop.INSTANCE.entity = entity;
            VoidVisuals.events().post(Events.TotemPop.INSTANCE);
            Events.TotemPop.INSTANCE.entity = null;
        }
    }

    @Inject(method = "onEntitiesDestroy", at = @At("TAIL"))
    private void vv$entitiesDestroyed(EntitiesDestroyS2CPacket packet, CallbackInfo ci) {
        packet.getEntityIds().forEach(id -> Modules.FAST_CRYSTAL.onRemoved(id));
    }

    /** Classify before vanilla spawns the blast particles, so the particle filter knows the source. */
    @Inject(method = "onExplosion", at = @At("HEAD"))
    private void vv$explosionHead(ExplosionS2CPacket packet, CallbackInfo ci) {
        if (!MinecraftClient.getInstance().isOnThread() || world == null) {
            return;
        }
        Vec3d c = packet.center();
        Box near = Box.of(c, 3, 3, 3);
        if (Modules.FAST_CRYSTAL.hidNear(c) || !world.getEntitiesByClass(EndCrystalEntity.class, near, e -> true).isEmpty()) {
            vv$lastSource = Events.Explosion.Source.END_CRYSTAL;
        } else if (!world.getEntitiesByClass(TntMinecartEntity.class, near.expand(1.5), e -> true).isEmpty()) {
            vv$lastSource = Events.Explosion.Source.TNT_MINECART;
        } else {
            vv$lastSource = Events.Explosion.Source.OTHER;
        }
        RecentExplosions.record(c.x, c.y, c.z, packet.radius(), vv$lastSource);
    }

    @Inject(method = "onExplosion", at = @At("TAIL"))
    private void vv$explosion(ExplosionS2CPacket packet, CallbackInfo ci) {
        Vec3d c = packet.center();
        Events.Explosion e = Events.Explosion.INSTANCE;
        e.x = c.x;
        e.y = c.y;
        e.z = c.z;
        e.radius = packet.radius();
        e.source = vv$lastSource;
        VoidVisuals.events().post(e);
    }
}
