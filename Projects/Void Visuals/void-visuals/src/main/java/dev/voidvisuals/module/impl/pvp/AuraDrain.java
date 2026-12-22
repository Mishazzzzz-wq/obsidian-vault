package dev.voidvisuals.module.impl.pvp;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

/** Uses up what Attack Aura's opponent has: a cobweb in their water, and no time to mend their armor. */
final class AuraDrain {
    private static final int SEARCH = 2;
    /** Ticks for the server to answer a placed cobweb. */
    private static final int WEB_WAIT = 10;
    /** Where on the floor under the water to aim, from the middle outwards. */
    private static final double[] SPOTS = {0.5, 0.15, 0.85};
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private int webWait;

    void tickTimer() {
        webWait--;
    }

    /** The opponent is mending: bottles in hand, or some armor taken off. */
    static boolean isMending(PlayerEntity target) {
        int worn = 0;
        for (EquipmentSlot slot : ARMOR) {
            worn += target.getEquippedStack(slot).isEmpty() ? 0 : 1;
        }
        return target.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE) || target.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE)
                || (worn > 0 && worn < ARMOR.length);
    }

    /** Places a cobweb into water the opponent put down, which removes it. Null when there's none in reach. */
    PlayerInput webWater(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, BlockPos own, AuraItems items) {
        int web = AttackAura.slot(self, s -> s.isOf(Items.COBWEB));
        if (web < 0 || webWait > 0) {
            return null;
        }
        World world = self.getEntityWorld();
        for (BlockPos pos : BlockPos.iterateOutwards(target.getBlockPos(), SEARCH, SEARCH, SEARCH)) {
            Vec3d spot = !pos.equals(own) && isPlacedWater(world, pos) ? visibleFloor(world, self, target, pos) : null;
            if (spot == null) {
                continue;
            }
            items.release(client);
            AttackAura.select(self, web);
            Vec3d eye = self.getEyePos();
            Vec3d to = spot.subtract(eye);
            AttackAura.turn(self, (float) Math.toDegrees(Math.atan2(-to.x, to.z)),
                    (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalLength())));
            // The game works out the crosshair before this runs, so the click comes a tick after the turn.
            if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && hit.getBlockPos().offset(hit.getSide()).equals(pos)) {
                client.interactionManager.interactBlock(self, Hand.MAIN_HAND, hit);
                self.swingHand(Hand.MAIN_HAND);
                webWait = WEB_WAIT;
            }
            return AuraItems.STAND;
        }
        return null;
    }

    /** A water source without a second one beside it on two sides: lakes and rivers have those, a bucket doesn't. */
    private static boolean isPlacedWater(World world, BlockPos pos) {
        if (!world.getBlockState(pos).isOf(Blocks.WATER) || !world.getFluidState(pos).isStill()) {
            return false;
        }
        int sources = 0;
        for (Direction side : Direction.Type.HORIZONTAL) {
            sources += world.getFluidState(pos.offset(side)).isStill() ? 1 : 0;
        }
        return sources < 2;
    }

    /** A point on the floor under {@code water} that can be clicked past the opponent, or null. */
    private static Vec3d visibleFloor(World world, ClientPlayerEntity self, PlayerEntity target, BlockPos water) {
        Vec3d eye = self.getEyePos();
        double reach = self.getBlockInteractionRange();
        for (double x : SPOTS) {
            for (double z : SPOTS) {
                Vec3d spot = new Vec3d(water.getX() + x, water.getY(), water.getZ() + z);
                if (eye.squaredDistanceTo(spot) > reach * reach || target.getBoundingBox().raycast(eye, spot).isPresent()) {
                    continue;
                }
                BlockHitResult hit = world.raycast(new RaycastContext(eye, spot.add(spot.subtract(eye).normalize().multiply(0.05)),
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, self));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().offset(hit.getSide()).equals(water)) {
                    return spot;
                }
            }
        }
        return null;
    }
}
