package dev.voidvisuals.mixin;

import dev.voidvisuals.module.impl.utility.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Freecam: no attacks, item use, block breaking, picking, dropping, swapping or slot changes for the real player. */
@Mixin(MinecraftClient.class)
public abstract class FreecamClientMixin {
    @Shadow
    @Final
    public GameOptions options;

    @Inject(method = "handleInputEvents", at = @At("HEAD"))
    private void vv$freecamDrainKeys(CallbackInfo ci) {
        if (!Freecam.active) {
            return;
        }
        for (KeyBinding k : options.hotbarKeys) {
            drain(k);
        }
        drain(options.swapHandsKey);
        drain(options.dropKey);
        drain(options.pickItemKey);
        drain(options.togglePerspectiveKey);
        drain(options.saveToolbarActivatorKey);
        drain(options.loadToolbarActivatorKey);
        drain(options.attackKey);
        drain(options.useKey);
    }

    private static void drain(KeyBinding k) {
        while (k.wasPressed()) {
            // Consumed: nothing reaches the real player.
        }
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void vv$freecamNoAttack(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.active) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void vv$freecamNoUse(CallbackInfo ci) {
        if (Freecam.active) {
            ci.cancel();
        }
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void vv$freecamNoBreak(boolean breaking, CallbackInfo ci) {
        if (Freecam.active) {
            ci.cancel();
        }
    }

    @Inject(method = "doItemPick", at = @At("HEAD"), cancellable = true)
    private void vv$freecamNoPick(CallbackInfo ci) {
        if (Freecam.active) {
            ci.cancel();
        }
    }
}
