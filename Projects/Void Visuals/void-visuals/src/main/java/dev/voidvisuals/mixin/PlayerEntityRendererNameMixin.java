package dev.voidvisuals.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.nameswitch.Nameswitch;
import dev.voidvisuals.nameswitch.OtherPlayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.EntityAttachmentType;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Nameswitch: in third person, shows the chosen name over your own head when enabled. Vanilla
 * never draws your own nametag, so this adds one, visible only on your screen. Other players' tags
 * get the name chosen for them.
 */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererNameMixin {
    /** Nametags draws its own tag for these players. */
    @ModifyReturnValue(method = "hasLabel(Lnet/minecraft/entity/PlayerLikeEntity;D)Z", at = @At("RETURN"))
    private boolean vv$ownNametag(boolean original, PlayerLikeEntity entity, double squaredDistance) {
        return original && !Modules.NAMETAGS.shows(entity);
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"))
    private void vv$nameswitchTag(PlayerLikeEntity entity, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity != client.player && state.displayName != null && entity instanceof PlayerEntity player) {
            Text other = OtherPlayers.get().nameFor(player.getGameProfile(), player.getScoreboardTeam());
            if (other != null) {
                state.displayName = other;
            }
            return;
        }
        if (entity != client.player || client.options.getPerspective().isFirstPerson() || client.options.hudHidden
                || Modules.NAMETAGS.shows(entity)) {
            return;
        }
        String name = Nameswitch.get().nameOverride();
        if (name == null) {
            return;
        }
        state.displayName = Text.literal(name);
        if (state.nameLabelPos == null) {
            Vec3d p = entity.getAttachments().getPointNullable(EntityAttachmentType.NAME_TAG, 0, entity.getLerpedYaw(tickDelta));
            state.nameLabelPos = p != null ? p : new Vec3d(0.0, entity.getHeight() + 0.5, 0.0);
        }
    }
}
