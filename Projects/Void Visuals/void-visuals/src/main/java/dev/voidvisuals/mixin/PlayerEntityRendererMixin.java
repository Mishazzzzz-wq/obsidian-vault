package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.voidvisuals.character.CharacterRenderer;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.ChamsRenderer;
import dev.voidvisuals.render.VVLayers;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** First-person arms: character arms, glass hands and hand chams. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @WrapOperation(method = "renderArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModelPart(Lnet/minecraft/client/model/ModelPart;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IILnet/minecraft/client/texture/Sprite;)V"))
    private void vv$arm(OrderedRenderCommandQueue queue, ModelPart part, MatrixStack matrices, RenderLayer layer, int light, int overlay,
                        Sprite sprite, Operation<Void> original, @Local(argsOnly = true) Identifier skin) {
        boolean right = ((PlayerEntityRenderer<?>) (Object) this).getModel().rightArm == part;
        if (CharacterRenderer.renderFirstPersonArm(queue, matrices, part, right, light)) {
            return;
        }
        if (Modules.GLASS_HANDS.isEnabled()) {
            queue.submitModelPart(part, matrices, VVLayers.glass(skin), light, Modules.GLASS_HANDS.rimOverlay(), null,
                    Modules.GLASS_HANDS.color(), null);
        } else {
            original.call(queue, part, matrices, layer, light, overlay, sprite);
        }
        if (Modules.CHAMS.isEnabled() && Modules.CHAMS.appliesToHands()) {
            ChamsRenderer.part(queue, part, matrices, skin, light);
        }
    }
}
