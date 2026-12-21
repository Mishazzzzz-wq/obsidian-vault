package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.RenderScope;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WeatherRendering.class)
public abstract class WeatherRenderingMixin {
    @Inject(method = "getPrecipitationAt", at = @At("RETURN"), cancellable = true)
    private void vv$precipitation(World world, BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        if (Modules.WEATHER_CHANGER.isEnabled() && world.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
            cir.setReturnValue(Modules.WEATHER_CHANGER.precipitation(cir.getReturnValue()));
        }
    }

    @ModifyExpressionValue(method = "renderPieces", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/ColorHelper;getWhite(F)I"))
    private int vv$tint(int color) {
        return Modules.WEATHER_CHANGER.isEnabled() ? Modules.WEATHER_CHANGER.tint(color) : color;
    }

    /** Rain splashes and sounds run in the client tick; they are visual too, so they follow the changer. */
    @Inject(method = "addParticlesAndSound", at = @At("HEAD"))
    private void vv$enter(CallbackInfo ci) {
        RenderScope.enter();
    }

    @Inject(method = "addParticlesAndSound", at = @At("RETURN"))
    private void vv$exit(CallbackInfo ci) {
        RenderScope.exit();
    }
}
