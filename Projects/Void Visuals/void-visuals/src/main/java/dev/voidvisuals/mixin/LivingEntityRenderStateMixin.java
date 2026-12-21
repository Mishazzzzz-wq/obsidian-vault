package dev.voidvisuals.mixin;

import dev.voidvisuals.render.ChamsKindHolder;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public abstract class LivingEntityRenderStateMixin implements ChamsKindHolder {
    @Unique
    private int vv$kind;

    @Override
    public int vv$chamsKind() {
        return vv$kind;
    }

    @Override
    public void vv$setChamsKind(int kind) {
        vv$kind = kind;
    }
}
