package dev.voidvisuals.mixin;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Reports your own attacks for hit visuals, and lets the shield modules pick the item they are made with. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void vv$attack(PlayerEntity player, Entity target, CallbackInfo ci) {
        Events.Attack.INSTANCE.target = target;
        VoidVisuals.events().post(Events.Attack.INSTANCE);
        Events.Attack.INSTANCE.target = null;
    }

    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void vv$shieldModulesBefore(PlayerEntity player, Entity target, CallbackInfo ci) {
        // The axe hit is the same in both, so Auto Stun Slam goes first and Shieldbreaker covers the rest.
        if (!Modules.AUTO_STUN_SLAM.isSlamming() && !Modules.AUTO_STUN_SLAM.beforeAttack(player, target)) {
            Modules.SHIELDBREAKER.beforeAttack(player, target);
        }
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    private void vv$shieldModulesAfter(PlayerEntity player, Entity target, CallbackInfo ci) {
        Modules.SHIELDBREAKER.afterAttack(player);
        Modules.AUTO_STUN_SLAM.afterAttack(player, target);
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    private void vv$fastCrystal(PlayerEntity player, Entity target, CallbackInfo ci) {
        Modules.FAST_CRYSTAL.afterAttack(player, target);
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void vv$autoAnchor(ClientPlayerEntity player, Hand hand, BlockHitResult hit, CallbackInfoReturnable<ActionResult> cir) {
        ActionResult result = Modules.AUTO_ANCHOR.onClick(player, hand, hit);
        if (result != null) {
            cir.setReturnValue(result);
        }
    }
}
