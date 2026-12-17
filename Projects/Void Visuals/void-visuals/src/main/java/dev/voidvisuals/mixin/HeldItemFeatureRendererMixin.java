package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.voidvisuals.cosmetic.WeaponRenderer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.HeldItemFeatureRenderer;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Third person: a player's held sword is drawn as their weapon cosmetic, if they wear one. */
@Mixin(HeldItemFeatureRenderer.class)
public abstract class HeldItemFeatureRendererMixin {
    @WrapOperation(method = "renderItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void vv$weapon(ItemRenderState itemState, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                           int overlay, int outline, Operation<Void> original,
                           @Local(argsOnly = true) ArmedEntityRenderState state, @Local(argsOnly = true) ItemStack stack) {
        if (state instanceof PlayerEntityRenderState player
                && WeaponRenderer.render(player.id, stack, itemState, matrices, queue, light)) {
            return;
        }
        original.call(itemState, matrices, queue, light, overlay, outline);
    }
}
