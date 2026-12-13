package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low fire, the underwater texture and the floating totem animation. */
@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayRendererMixin {
    @ModifyArg(method = "renderFireOverlay", index = 1,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V"))
    private static float vv$fireHeight(float y) {
        return Modules.LOW_FIRE.isEnabled() ? Modules.LOW_FIRE.offsetY(y) : y;
    }

    @ModifyArg(method = "renderFireOverlay", index = 3,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/VertexConsumer;color(FFFF)Lnet/minecraft/client/render/VertexConsumer;"))
    private static float vv$fireAlpha(float alpha) {
        return Modules.LOW_FIRE.isEnabled() ? Modules.LOW_FIRE.alpha(alpha) : alpha;
    }

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void vv$underwater(MinecraftClient client, MatrixStack matrices, VertexConsumerProvider consumers, CallbackInfo ci) {
        if (Modules.CLEAR_VIEW.removeWaterOverlay()) {
            ci.cancel();
        }
    }

    /** The floating item is only ever a death protector (totem), shown when yours pops. */
    @WrapOperation(method = "renderFloatingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V"))
    private void vv$totemScale(MatrixStack matrices, float x, float y, float z, Operation<Void> original) {
        float s = Modules.TOTEM_POPS.floatingScale();
        original.call(matrices, x * s, y * s, z * s);
    }
}
