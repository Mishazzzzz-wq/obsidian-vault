package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.RenderScope;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Visual-only time and weather: overrides apply to the client world inside {@link RenderScope} only. */
@Mixin(World.class)
public abstract class WorldMixin {
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true)
    private void vv$timeOfDay(CallbackInfoReturnable<Long> cir) {
        if (RenderScope.active() && (Object) this instanceof ClientWorld && Modules.TIME_CHANGER.isEnabled()) {
            cir.setReturnValue(Modules.TIME_CHANGER.timeOfDay());
        }
    }

    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void vv$rain(float tickProgress, CallbackInfoReturnable<Float> cir) {
        if (RenderScope.active() && (Object) this instanceof ClientWorld && Modules.WEATHER_CHANGER.isEnabled()) {
            cir.setReturnValue(Modules.WEATHER_CHANGER.rainGradient(tickProgress));
        }
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void vv$thunder(float tickProgress, CallbackInfoReturnable<Float> cir) {
        if (RenderScope.active() && (Object) this instanceof ClientWorld && Modules.WEATHER_CHANGER.isEnabled()) {
            cir.setReturnValue(Modules.WEATHER_CHANGER.thunderGradient(tickProgress));
        }
    }
}
