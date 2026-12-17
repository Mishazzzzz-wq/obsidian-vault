package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.module.impl.visuals.CustomSky;
import dev.voidvisuals.render.FrameState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.memory.ObjectAllocator;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void vv$captureFrame(ObjectAllocator allocator, RenderTickCounter tickCounter, boolean renderBlockOutline, Camera camera,
                                 Matrix4f positionMatrix, Matrix4f basicProjectionMatrix, Matrix4f projectionMatrix,
                                 GpuBufferSlice fogBuffer, Vector4f fogColor, boolean renderSky, CallbackInfo ci) {
        FrameState.capture(camera, positionMatrix, basicProjectionMatrix, tickCounter.getTickProgress(false));
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;renderClouds(Lnet/minecraft/client/render/FrameGraphBuilder;Lnet/minecraft/client/option/CloudRenderMode;Lnet/minecraft/util/math/Vec3d;JFIF)V"))
    private void vv$clouds(WorldRenderer self, FrameGraphBuilder builder, CloudRenderMode mode, Vec3d cameraPos, long time,
                           float tickProgress, int color, float height, Operation<Void> original) {
        CustomSky sky = Modules.CUSTOM_SKY;
        if (sky.isEnabled()) {
            if (sky.hideClouds()) {
                return;
            }
            original.call(self, builder, mode, cameraPos, time, tickProgress, sky.cloudColor(color), sky.cloudHeight(height));
            return;
        }
        original.call(self, builder, mode, cameraPos, time, tickProgress, color, height);
    }

    /**
     * Noclip Freecam: vanilla turns chunk culling off for a spectator whose camera is inside an
     * opaque block; the noclip camera gets the same rule so walls don't render as empty void.
     */
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;isSpectator()Z"))
    private boolean vv$noclipCulling(ClientPlayerEntity player, Operation<Boolean> original) {
        return original.call(player) || dev.voidvisuals.module.impl.utility.Freecam.noclipActive();
    }
}
