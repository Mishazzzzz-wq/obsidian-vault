package dev.voidvisuals.mixin;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observes your own attacks for hit visuals. The attack itself is untouched. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void vv$attack(PlayerEntity player, Entity target, CallbackInfo ci) {
        Events.Attack.INSTANCE.target = target;
        VoidVisuals.events().post(Events.Attack.INSTANCE);
        Events.Attack.INSTANCE.target = null;
    }
}
