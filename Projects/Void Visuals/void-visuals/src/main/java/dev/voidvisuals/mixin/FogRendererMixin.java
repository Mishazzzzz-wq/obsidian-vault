package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.voidvisuals.render.FogController;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.fog.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.nio.ByteBuffer;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @WrapOperation(
            method = "applyFog(Lnet/minecraft/client/render/Camera;ILnet/minecraft/client/render/RenderTickCounter;FLnet/minecraft/client/world/ClientWorld;)Lorg/joml/Vector4f;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"))
    private void vv$fog(FogRenderer self, ByteBuffer buffer, int pos, Vector4f color, float envStart, float envEnd, float rdStart,
                        float rdEnd, float skyEnd, float cloudEnd, Operation<Void> original, @Local(argsOnly = true) Camera camera) {
        FogController.apply(camera, color, envStart, envEnd, rdStart, rdEnd, skyEnd, cloudEnd);
        original.call(self, buffer, pos, color, FogController.envStart, FogController.envEnd, FogController.rdStart,
                FogController.rdEnd, FogController.skyEnd, FogController.cloudEnd);
    }
}
