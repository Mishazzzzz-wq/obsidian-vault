package dev.voidvisuals.mixin;

import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A click with a spear is a stab, not an attack on one entity, so the shield modules would never hear of it. When one
 * of them would take the hit over, this turns the stab into a normal attack, with an axe's reach.
 */
@Mixin(MinecraftClient.class)
public abstract class SpearAttackMixin {
    @Shadow
    public ClientPlayerEntity player;
    @Shadow
    public ClientPlayerInteractionManager interactionManager;

    @Inject(method = "doAttack", cancellable = true, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerInteractionManager;attackWithPiercingWeapon(Lnet/minecraft/component/type/PiercingWeaponComponent;)V"))
    private void vv$attackInsteadOfStab(CallbackInfoReturnable<Boolean> cir) {
        Entity target = vv$lookedAt();
        if (target != null && (Modules.AUTO_STUN_SLAM.wants(player, target) || Modules.SHIELDBREAKER.wants(player, target))) {
            interactionManager.attackEntity(player, target);
            player.swingHand(Hand.MAIN_HAND);
            cir.setReturnValue(true);
        }
    }

    /** The entity under the crosshair at normal reach. The game's own answer uses the spear's, which skips close ones. */
    @Unique
    private Entity vv$lookedAt() {
        Vec3d eye = player.getEyePos();
        double reach = player.getEntityInteractionRange();
        Vec3d end = eye.add(player.getRotationVec(1f).multiply(reach));
        BlockHitResult wall = player.getEntityWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE, player));
        EntityHitResult hit = ProjectileUtil.raycast(player, eye, wall.getPos(),
                player.getBoundingBox().stretch(end.subtract(eye)).expand(1), entity -> !entity.isSpectator() && entity.canHit(), reach * reach);
        return hit == null ? null : hit.getEntity();
    }
}
