package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @Unique
    private boolean vv$scaled;

    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", shift = At.Shift.AFTER, ordinal = 0))
    private void vv$offsets(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress,
                            ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                            CallbackInfo ci) {
        boolean mainHand = hand == Hand.MAIN_HAND;
        Arm arm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
        boolean right = arm == Arm.RIGHT;
        if (Modules.ITEM_VIEW.isEnabled()) {
            Modules.ITEM_VIEW.transform(matrices, mainHand, right);
        }
        if (Modules.LOW_SHIELD.isEnabled()) {
            Modules.LOW_SHIELD.transform(matrices, item, mainHand, right);
        }
    }

    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), ordinal = 3, argsOnly = true)
    private float vv$noEquipDip(float equipProgress) {
        return Modules.ITEM_VIEW.isEnabled() && Modules.ITEM_VIEW.noEquipDip() ? 0f : equipProgress;
    }

    @Inject(method = "renderItem", at = @At("HEAD"))
    private void vv$scaleItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, MatrixStack matrices,
                              OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        vv$scaled = false;
        if (Modules.ITEM_VIEW.isEnabled() && context.isFirstPerson()) {
            boolean mainHand = (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) == (entity.getMainArm() == Arm.RIGHT);
            matrices.push();
            Modules.ITEM_VIEW.scaleItem(matrices, mainHand);
            vv$scaled = true;
        }
    }

    @Inject(method = "renderItem", at = @At("RETURN"))
    private void vv$unscaleItem(LivingEntity entity, ItemStack stack, ItemDisplayContext context, MatrixStack matrices,
                                OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (vv$scaled) {
            matrices.pop();
            vv$scaled = false;
        }
    }
}
