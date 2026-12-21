package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.module.impl.visuals.Chams;
import dev.voidvisuals.render.ChamsKindHolder;
import dev.voidvisuals.render.ChamsRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Chams: after vanilla submits a visible player model, submit it again with the depth-tested chams
 * layers. Invisible players are skipped, and the layers never pass the depth test through walls.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Shadow
    protected EntityModel<?> model;

    @Shadow
    public abstract Identifier getTexture(LivingEntityRenderState state);

    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(value = "INVOKE", shift = At.Shift.AFTER,
                    target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IIILnet/minecraft/client/texture/Sprite;ILnet/minecraft/client/render/command/ModelCommandRenderer$CrumblingOverlayCommand;)V"))
    private void vv$chams(LivingEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera,
                          CallbackInfo ci) {
        if (state.invisible) {
            return;
        }
        int kind = ((ChamsKindHolder) state).vv$chamsKind();
        if (kind == Chams.KIND_STAFF) {
            ChamsRenderer.staffOutline(queue, model, state, matrices, getTexture(state), state.light);
            return;
        }
        if (Modules.CHAMS.isEnabled() && Modules.CHAMS.appliesTo(kind)) {
            ChamsRenderer.model(queue, model, state, matrices, getTexture(state), state.light);
        }
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void vv$chamsKind(LivingEntity entity, LivingEntityRenderState state, float tickProgress, CallbackInfo ci) {
        int kind = Chams.KIND_NONE;
        if (entity instanceof PlayerEntity) {
            kind = Modules.STAFF_ALERT.outlines(entity.getUuid()) ? Chams.KIND_STAFF
                    : entity == MinecraftClient.getInstance().player ? Chams.KIND_SELF : Chams.KIND_OTHER;
        }
        ((ChamsKindHolder) state).vv$setChamsKind(kind);
        // Player ESP: vanilla used the team color for the outline that PlayerEspMixin turned on.
        if (Modules.PLAYER_ESP.outlines(entity)) {
            state.outlineColor = Modules.PLAYER_ESP.outlineColor(entity);
        }
    }
}
