package dev.voidvisuals.mixin;

import dev.voidvisuals.module.impl.utility.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freecam: the mouse turns the camera, and the scroll wheel changes flying speed instead of the hotbar slot. */
@Mixin(Mouse.class)
public abstract class FreecamMouseMixin {
    @Shadow
    @Final
    private MinecraftClient client;

    @Redirect(method = "updateMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"))
    private void vv$freecamLook(ClientPlayerEntity player, double dx, double dy) {
        if (Freecam.active) {
            Freecam.get().look(dx, dy);
        } else {
            player.changeLookDirection(dx, dy);
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void vv$freecamScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (Freecam.active && client.currentScreen == null && vertical != 0) {
            Freecam.get().scroll(vertical);
            ci.cancel();
        }
    }
}
