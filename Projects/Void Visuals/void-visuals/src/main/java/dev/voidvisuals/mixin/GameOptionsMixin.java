package dev.voidvisuals.mixin;

import dev.voidvisuals.ui.VVScreen;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While the Void Visuals menu is open, the vanilla menu blur uses the menu's own animated radius
 * (Settings -> Blur Strength, faded in with the open animation) instead of the video option.
 */
@Mixin(GameOptions.class)
public abstract class GameOptionsMixin {
    @Inject(method = "getMenuBackgroundBlurrinessValue", at = @At("HEAD"), cancellable = true)
    private void voidvisuals$menuBlur(CallbackInfoReturnable<Integer> cir) {
        int radius = VVScreen.menuBlurRadius();
        if (radius >= 0) {
            cir.setReturnValue(radius);
        }
    }
}
