package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Attack Aura: while it has a target, it presses the movement keys. */
@Mixin(KeyboardInput.class)
public abstract class AttackAuraInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void vv$auraMovement(CallbackInfo ci) {
        PlayerInput input = Modules.ATTACK_AURA.input();
        if (input != null) {
            this.playerInput = input;
            this.movementVector = new Vec2f(0f, input.forward() ? 1f : 0f);
        }
    }
}
