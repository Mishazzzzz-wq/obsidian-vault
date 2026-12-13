package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Swing animation speed for your own hand. The swing packet is sent on every swing regardless of
 * this duration, so only the animation changes.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
    private void vv$swingDuration(CallbackInfoReturnable<Integer> cir) {
        if (Modules.ITEM_VIEW.isEnabled() && (Object) this == MinecraftClient.getInstance().player) {
            cir.setReturnValue(Modules.ITEM_VIEW.swingDuration(cir.getReturnValueI()));
        }
    }
}
