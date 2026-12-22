package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets Fast Crystal shorten the wait between uses while the use key is held. */
@Mixin(MinecraftClient.class)
public abstract class UseDelayMixin {
    @Shadow
    private int itemUseCooldown;

    /** Right after the game sets its own delay, before the item is used and may run out. */
    @Inject(method = "doItemUse", at = @At(value = "FIELD", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/MinecraftClient;itemUseCooldown:I"))
    private void vv$useDelay(CallbackInfo ci) {
        itemUseCooldown = Modules.FAST_CRYSTAL.useDelay(itemUseCooldown);
    }
}
