package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Player ESP: tells the renderer that a player has the glowing outline. Mods that skip hidden entities ask
 * this method too, so they keep drawing outlined players behind walls.
 */
@Mixin(MinecraftClient.class)
public abstract class PlayerEspMixin {
    @ModifyReturnValue(method = "hasOutline", at = @At("RETURN"))
    private boolean vv$playerEsp(boolean original, Entity entity) {
        return original || Modules.PLAYER_ESP.outlines(entity);
    }
}
