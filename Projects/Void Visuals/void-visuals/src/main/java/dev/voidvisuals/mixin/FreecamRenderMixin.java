package dev.voidvisuals.mixin;

import dev.voidvisuals.module.impl.utility.Freecam;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freecam: optionally no first-person hand while flying. */
@Mixin(GameRenderer.class)
public abstract class FreecamRenderMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void vv$freecamHand(float tickProgress, boolean sleeping, Matrix4f positionMatrix, CallbackInfo ci) {
        if (Freecam.hideHand()) {
            ci.cancel();
        }
    }
}
