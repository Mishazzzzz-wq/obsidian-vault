package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.post.PostFx;
import dev.voidvisuals.render.sky.SkyState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.render.state.SkyRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRendering.class)
public abstract class SkyRenderingMixin {
    @Unique
    private static final float[] VV_PARAMS = new float[32];

    @Inject(method = "renderTopSky", at = @At("HEAD"), cancellable = true)
    private void vv$topSky(int skyColor, CallbackInfo ci) {
        if (Modules.CUSTOM_SKY.replacesSky()) {
            Modules.CUSTOM_SKY.fillSky(VV_PARAMS);
            PostFx.drawSky(VV_PARAMS);
            ci.cancel();
        }
    }

    @Inject(method = "renderGlowingSky", at = @At("HEAD"), cancellable = true)
    private void vv$glowingSky(MatrixStack matrices, float solarAngle, int color, CallbackInfo ci) {
        if (Modules.CUSTOM_SKY.replacesSky()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
    private void vv$stars(float brightness, MatrixStack matrices, CallbackInfo ci) {
        if (Modules.CUSTOM_SKY.drawsOwnStars()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderSun", at = @At("HEAD"), cancellable = true)
    private void vv$sun(float alpha, MatrixStack matrices, CallbackInfo ci) {
        if (Modules.CUSTOM_SKY.hideSun()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderMoon", at = @At("HEAD"), cancellable = true)
    private void vv$moon(CallbackInfo ci) {
        if (Modules.CUSTOM_SKY.hideMoon()) {
            ci.cancel();
        }
    }

    @Inject(method = "updateRenderState", at = @At("TAIL"))
    private void vv$captureSky(ClientWorld world, float tickProgress, Camera camera, SkyRenderState state, CallbackInfo ci) {
        SkyState.capture(state);
    }
}
