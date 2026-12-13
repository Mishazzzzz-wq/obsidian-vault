package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.model.Model;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.ModelCommandRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EndCrystalEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Crystal model size and tint. Only the drawn model changes; the hitbox is untouched. */
@Mixin(EndCrystalEntityRenderer.class)
public abstract class EndCrystalEntityRendererMixin {
    @org.spongepowered.asm.mixin.Unique
    private static final String RENDER = "render(Lnet/minecraft/client/render/entity/state/EndCrystalEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V";

    @WrapOperation(method = RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V", ordinal = 0))
    private void vv$scale(MatrixStack matrices, float x, float y, float z, Operation<Void> original) {
        float s = Modules.CRYSTAL_VISUALS.modelScale();
        original.call(matrices, x * s, y * s, z * s);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @WrapOperation(method = RENDER, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"))
    private void vv$tint(OrderedRenderCommandQueue queue, Model model, Object state, MatrixStack matrices, RenderLayer layer, int light,
                         int overlay, int outlineColor, ModelCommandRenderer.CrumblingOverlayCommand crumbling, Operation<Void> original) {
        int tint = Modules.CRYSTAL_VISUALS.tintColor();
        if (tint == -1) {
            original.call(queue, model, state, matrices, layer, light, overlay, outlineColor, crumbling);
        } else {
            queue.submitModel(model, state, matrices, layer, light, overlay, tint, null, outlineColor, crumbling);
        }
    }
}
