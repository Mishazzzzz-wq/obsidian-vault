package dev.voidvisuals.mixin;

import dev.voidvisuals.nameswitch.Nameswitch;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nameswitch: your own player wears the chosen skin (only on your screen). */
@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void vv$nameswitchSkin(CallbackInfoReturnable<SkinTextures> cir) {
        if ((Object) this != MinecraftClient.getInstance().player) {
            return;
        }
        SkinTextures override = Nameswitch.get().skinOverride();
        if (override != null) {
            cir.setReturnValue(override);
        }
        String devModel = System.getProperty("voidvisuals.devSkinModel");
        if (devModel != null) {
            // Dev only: force slim or wide arms to check cosmetics on both models.
            SkinTextures s = cir.getReturnValue();
            cir.setReturnValue(new SkinTextures(s.body(), s.cape(), s.elytra(),
                    devModel.equals("slim") ? net.minecraft.entity.player.PlayerSkinType.SLIM
                            : net.minecraft.entity.player.PlayerSkinType.WIDE, s.secure()));
        }
    }
}
