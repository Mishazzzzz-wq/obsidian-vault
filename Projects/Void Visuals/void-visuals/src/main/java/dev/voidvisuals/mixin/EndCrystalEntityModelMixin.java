package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.render.entity.model.EndCrystalEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Crystal spin speed and bob, applied to the model pose only. */
@Mixin(EndCrystalEntityModel.class)
public abstract class EndCrystalEntityModelMixin {
    @org.spongepowered.asm.mixin.Unique
    private static final String SET_ANGLES = "setAngles(Lnet/minecraft/client/render/entity/state/EndCrystalEntityRenderState;)V";

    @ModifyVariable(method = SET_ANGLES, at = @At("STORE"), ordinal = 0)
    private float vv$spin(float rotation) {
        return rotation * Modules.CRYSTAL_VISUALS.spinSpeed();
    }

    @WrapOperation(method = SET_ANGLES, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/entity/EndCrystalEntityRenderer;getYOffset(F)F"))
    private float vv$bounce(float age, Operation<Float> original) {
        return original.call(Modules.CRYSTAL_VISUALS.noBounce() ? 0f : age);
    }
}
