package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Attack Aura, Auto Miner, Base Hunter and Schematic Builder press the movement keys while they have something to do. */
@Mixin(KeyboardInput.class)
public abstract class AutomationInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"))
    private void vv$automaticMovement(CallbackInfo ci) {
        PlayerInput input = Modules.ATTACK_AURA.input();
        if (input == null) {
            input = Modules.AUTO_MINER.input();
        }
        if (input == null) {
            input = Modules.BASE_HUNTER.input();
        }
        if (input == null) {
            input = Modules.SCHEMATIC_BUILDER.input();
        }
        if (input != null) {
            this.playerInput = input;
            this.movementVector = new Vec2f(vv$axis(input.left(), input.right()), vv$axis(input.forward(), input.backward())).normalize();
        }
    }

    @Unique
    private static float vv$axis(boolean positive, boolean negative) {
        return positive == negative ? 0f : positive ? 1f : -1f;
    }
}
