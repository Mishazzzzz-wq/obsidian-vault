package dev.voidvisuals.mixin;

import dev.voidvisuals.cosmetic.Emotes;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.voidvisuals.character.CharacterRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies emotes (yours, and other mod users' from the cosmetics server) to the player model, and
 * hides the vanilla body while a character is drawn in its place.
 */
@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin {
    @Unique
    private boolean vv$hidden;

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void voidvisuals$emote(PlayerEntityRenderState state, CallbackInfo ci) {
        PlayerEntityModel model = (PlayerEntityModel) (Object) this;
        Emotes.apply(model, state.id);
        boolean hide = CharacterRenderer.hidesBody(state.id);
        if (hide || vv$hidden) {
            model.head.visible = !hide;
            model.body.visible = !hide;
            model.rightArm.visible = !hide;
            model.leftArm.visible = !hide;
            model.rightLeg.visible = !hide;
            model.leftLeg.visible = !hide;
            vv$hidden = hide;
        }
    }
}
