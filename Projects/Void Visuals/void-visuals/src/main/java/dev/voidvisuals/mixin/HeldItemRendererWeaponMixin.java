package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.voidvisuals.cosmetic.WeaponRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** First person: your held weapon is drawn as its cosmetic, if you wear one, and at your size. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererWeaponMixin {
    @WrapOperation(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void vv$weapon(ItemRenderState itemState, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                           int overlay, int outline, Operation<Void> original,
                           @Local(argsOnly = true) LivingEntity entity, @Local(argsOnly = true) ItemStack stack) {
        if (WeaponRenderer.render(entity.getId(), stack, itemState, matrices, queue, light)) {
            return;
        }
        boolean pushed = WeaponRenderer.pushSize(entity.getId(), stack, itemState, matrices);
        original.call(itemState, matrices, queue, light, overlay, outline);
        if (pushed) {
            matrices.pop();
        }
    }
}
