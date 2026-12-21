package dev.voidvisuals.mixin;

import dev.voidvisuals.module.impl.utility.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Freecam: optionally hide your own standing body. */
@Mixin(EntityRenderManager.class)
public abstract class FreecamEntityRenderMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void vv$freecamBody(E entity, Frustum frustum, double x, double y, double z,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.hideBody() && entity == MinecraftClient.getInstance().player) {
            cir.setReturnValue(false);
        }
    }
}
