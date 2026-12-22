package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The game skips entities in chunk sections it hasn't built yet, such as a sealed cave you never looked
 * into. Without this, Player ESP's Outline style would miss players there.
 */
@Mixin(WorldRenderer.class)
public abstract class PlayerEspWorldMixin {
    @ModifyExpressionValue(method = "fillEntityRenderStates", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;isRenderingReady(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean vv$drawOutlinedPlayers(boolean ready, @Local Entity entity) {
        return ready || Modules.PLAYER_ESP.outlines(entity);
    }
}
