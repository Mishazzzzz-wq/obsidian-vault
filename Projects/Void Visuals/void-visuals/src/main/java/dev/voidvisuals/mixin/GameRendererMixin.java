package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.CameraShake;
import dev.voidvisuals.render.RenderScope;
import dev.voidvisuals.render.post.PostFx;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void vv$enterRender(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        RenderScope.enter();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void vv$exitRender(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        RenderScope.exit();
    }

    /** After the world, before the hand: renderWorld's only depth clear. */
    @Inject(method = "renderWorld", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/CommandEncoder;clearDepthTexture(Lcom/mojang/blaze3d/textures/GpuTexture;D)V"))
    private void vv$worldStage(RenderTickCounter tickCounter, CallbackInfo ci) {
        PostFx.worldStage();
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;rotate()V"))
    private void vv$beforeGui(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        PostFx.beforeGui();
    }

    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/GuiRenderer;render(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V", shift = At.Shift.AFTER))
    private void vv$afterGui(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        PostFx.afterGui();
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("RETURN"))
    private void vv$cameraShake(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        CameraShake.apply(matrices, Modules.SHOCKWAVE.shakeStrength());
    }

    /** No Hurt Cam: scales vanilla's damage tilt strength (the method's only option read). */
    @WrapOperation(method = "tiltViewWhenHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;"))
    private Object vv$hurtTilt(SimpleOption<?> option, Operation<Object> original) {
        Object value = original.call(option);
        double scale = Modules.NO_HURT_CAM.tiltScale();
        if (scale != 1.0 && value instanceof Double d) {
            return d * scale;
        }
        return value;
    }

    /** No Hurt Cam: skips the sideways roll while dying (the method's first rotation). */
    @WrapOperation(method = "tiltViewWhenHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lorg/joml/Quaternionfc;)V", ordinal = 0))
    private void vv$deathRoll(MatrixStack matrices, Quaternionfc rotation, Operation<Void> original) {
        if (!Modules.NO_HURT_CAM.hideDeathRoll()) {
            original.call(matrices, rotation);
        }
    }
}
