package dev.voidvisuals.mixin;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reports your own attacks for hit visuals, and lets Shieldbreaker pick the item they are made with. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void vv$attack(PlayerEntity player, Entity target, CallbackInfo ci) {
        Events.Attack.INSTANCE.target = target;
        VoidVisuals.events().post(Events.Attack.INSTANCE);
        Events.Attack.INSTANCE.target = null;
    }

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void vv$shieldbreakerBefore(PlayerEntity player, Entity target, CallbackInfo ci) {
        Modules.SHIELDBREAKER.beforeAttack(player, target);
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    private void vv$shieldbreakerAfter(PlayerEntity player, Entity target, CallbackInfo ci) {
        Modules.SHIELDBREAKER.afterAttack(player);
    }
}
