package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Swaps the vanilla crosshair sprite for the custom crosshair, keeping vanilla's visibility checks. */
@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V"))
    private void vv$crosshair(DrawContext context, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height,
                              Operation<Void> original) {
        if (Modules.CROSSHAIR.isEnabled()) {
            Modules.CROSSHAIR.render(context);
        } else {
            original.call(context, pipeline, sprite, x, y, width, height);
        }
    }
}
