package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.util.Aim;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** Finds where to click to put something into a block's place, and clicks there. Normal reach, never through anything. */
final class AuraPlace {
    /** Where on a face to aim, from the middle outwards. */
    private static final double[] SPOTS = {0.5, 0.1, 0.9};
    private static final Direction[] SIDES =
            {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};

    private AuraPlace() {
    }

    /** A point to click so that something lands in {@code cell}, seen past the opponent, or null. */
    static Vec3d find(ClientPlayerEntity self, PlayerEntity target, BlockPos cell) {
        World world = self.getEntityWorld();
        Vec3d eye = self.getEyePos();
        double reach = self.getBlockInteractionRange() - 0.1;
        for (Direction side : SIDES) {
            BlockPos support = cell.offset(side);
            BlockState state = world.getBlockState(support);
            if (state.getOutlineShape(world, support).isEmpty() || state.hasBlockEntity()
                    || state.createScreenHandlerFactory(world, support) != null) {
                continue;
            }
            for (double a : SPOTS) {
                for (double b : SPOTS) {
                    Vec3d point = onFace(cell, side, a, b);
                    // A little further, because plates and other flat blocks don't fill their place.
                    BlockHitResult hit = look(self, point.add(point.subtract(eye).normalize()), RaycastContext.FluidHandling.NONE);
                    if (fills(hit, cell) && hit.getBlockPos().equals(support) && eye.squaredDistanceTo(hit.getPos()) <= reach * reach
                            && (target == null || target.getBoundingBox().raycast(eye, hit.getPos()).isEmpty())) {
                        return hit.getPos();
                    }
                }
            }
        }
        return null;
    }

    private static Vec3d onFace(BlockPos cell, Direction side, double a, double b) {
        double at = side.getDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
        return Vec3d.of(cell).add(switch (side.getAxis()) {
            case X -> new Vec3d(at, a, b);
            case Y -> new Vec3d(a, at, b);
            case Z -> new Vec3d(a, b, at);
        });
    }

    /** Turns towards {@code point} and clicks once the crosshair would fill {@code cell}. Returns whether it clicked. */
    static boolean click(MinecraftClient client, ClientPlayerEntity self, BlockPos cell, Vec3d point) {
        Aim.at(self, point);
        // The game works out the crosshair before this runs, so the click comes a tick after the turn.
        if (!(client.crosshairTarget instanceof BlockHitResult hit) || !fills(hit, cell)) {
            return false;
        }
        client.interactionManager.interactBlock(self, Hand.MAIN_HAND, hit);
        self.swingHand(Hand.MAIN_HAND);
        return true;
    }

    static boolean fills(BlockHitResult hit, BlockPos cell) {
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().offset(hit.getSide()).equals(cell);
    }

    static BlockHitResult look(ClientPlayerEntity self, Vec3d to, RaycastContext.FluidHandling fluids) {
        return self.getEntityWorld().raycast(new RaycastContext(self.getEyePos(), to, RaycastContext.ShapeType.OUTLINE, fluids, self));
    }

    /** What a bucket used right now would hit. */
    static BlockHitResult lookAhead(ClientPlayerEntity self, RaycastContext.FluidHandling fluids) {
        return look(self, self.getEyePos().add(self.getRotationVector().multiply(self.getBlockInteractionRange())), fluids);
    }

    /** The cobwebs holding an entity. */
    static List<BlockPos> websAround(Entity entity) {
        List<BlockPos> webs = new ArrayList<>();
        Box box = entity.getBoundingBox().contract(1e-3);
        for (BlockPos pos : BlockPos.iterate(BlockPos.ofFloored(box.minX, box.minY, box.minZ), BlockPos.ofFloored(box.maxX, box.maxY, box.maxZ))) {
            if (entity.getEntityWorld().getBlockState(pos).isOf(Blocks.COBWEB)) {
                webs.add(pos.toImmutable());
            }
        }
        return webs;
    }

    static boolean inWeb(Entity entity) {
        return !websAround(entity).isEmpty();
    }
}
