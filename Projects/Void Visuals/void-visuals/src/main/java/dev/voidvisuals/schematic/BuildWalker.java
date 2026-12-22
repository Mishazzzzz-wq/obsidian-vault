package dev.voidvisuals.schematic;

import dev.voidvisuals.mine.Digging;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Item;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;
import java.util.Set;

/** Walks a planned way, sneaking beside every drop, and stacks blocks under itself or digs them away again. */
public final class BuildWalker {
    public static final PlayerInput STAND = keys(false, false, false);
    public static final PlayerInput SNEAK = keys(false, false, true);
    private static final double ARRIVED = 0.25;
    private static final int STUCK = 100;

    public enum Result { GOING, ARRIVED, FAILED }

    private final BuildBag bag;
    /** Blocks put down only to stand on or build against. */
    private final Set<BlockPos> scaffold;
    private ClientWorld world;
    private List<BlockPos> path;
    private Item block;
    private PlayerInput input = STAND;
    private int step;
    private int ticks;
    private boolean digging;

    public BuildWalker(BuildBag bag, Set<BlockPos> scaffold) {
        this.bag = bag;
        this.scaffold = scaffold;
    }

    private static PlayerInput keys(boolean forward, boolean jump, boolean sneak) {
        return new PlayerInput(forward, false, false, false, jump, sneak, false);
    }

    /** @param block what to stack, or null if the way needs none */
    public void start(ClientWorld world, List<BlockPos> path, Item block) {
        this.world = world;
        this.path = path;
        this.block = block;
        step = 1;
        ticks = 0;
    }

    public PlayerInput input() {
        return input;
    }

    public Result tick(MinecraftClient client, ClientPlayerEntity self, Pace pace) {
        input = STAND;
        if (step >= path.size()) {
            letGo(client);
            return Result.ARRIVED;
        }
        if (++ticks > STUCK) {
            letGo(client);
            return Result.FAILED;
        }
        BlockPos from = path.get(step - 1);
        BlockPos to = path.get(step);
        double away = away(self, to);
        if (away < ARRIVED && Math.abs(self.getY() - to.getY()) < 0.3 && self.isOnGround()) {
            step++;
            ticks = 0;
            letGo(client);
            return tick(client, self, pace);
        }
        if (away > 2.2 || self.getY() < Math.min(from.getY(), to.getY()) - 0.6) {
            letGo(client);
            return Result.FAILED;
        }
        if (from.getX() == to.getX() && from.getZ() == to.getZ()) {
            return to.getY() > from.getY() ? stack(client, self, pace, from) : digDown(client, self, pace, from.down());
        }
        letGo(client);
        if (self.isOnGround() && !BuildPlanner.canStand(world, to)) {
            return Result.FAILED;
        }
        boolean up = to.getY() > from.getY() && self.getY() < to.getY() - 0.3;
        // Sneaking holds you on the edge, so not where the way leads down.
        boolean sneak = to.getY() >= from.getY() && (BuildPlanner.isEdge(world, from) || BuildPlanner.isEdge(world, to));
        // Over the place and still falling: no more pushing.
        walk(self, pace, to, up, sneak, away < 0.15);
        return Result.GOING;
    }

    /** One tick towards the middle of a block. */
    public void center(ClientPlayerEntity self, Pace pace, BlockPos on) {
        walk(self, pace, on, false, true, away(self, on) < 0.05);
    }

    public static double away(ClientPlayerEntity self, BlockPos pos) {
        return Math.hypot(pos.getX() + 0.5 - self.getX(), pos.getZ() + 0.5 - self.getZ());
    }

    private void walk(ClientPlayerEntity self, Pace pace, BlockPos to, boolean up, boolean sneak, boolean there) {
        float yaw = (float) Math.toDegrees(Math.atan2(self.getX() - to.getX() - 0.5, to.getZ() + 0.5 - self.getZ()));
        if (!there) {
            pace.turn(self, yaw, 25);
        }
        boolean facing = !there && Math.abs(MathHelper.wrapDegrees(yaw - self.getYaw())) < 15;
        input = keys(facing, facing && up && self.isOnGround(), sneak);
    }

    /** Jumps and puts a block where the feet were. */
    private Result stack(MinecraftClient client, ClientPlayerEntity self, Pace pace, BlockPos from) {
        BlockState there = world.getBlockState(from);
        if (!there.isReplaceable()) {
            input = SNEAK; // It's down already: land on it.
            if (self.isOnGround()) {
                center(self, pace, from);
            }
            return Result.GOING;
        }
        if (self.isOnGround() && away(self, from) > 0.2) {
            walk(self, pace, from, false, true, false);
            return Result.GOING;
        }
        if (block == null || !bag.select(client, self, block)) {
            return Result.FAILED;
        }
        boolean down = self.getPitch() > 80;
        if (!self.isOnGround() && self.getY() >= from.getY() + 1 && down && client.crosshairTarget instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && fills(hit, from)) {
            place(client, self, hit);
            scaffold.add(from);
        }
        pace.turn(self, self.getYaw(), 90);
        input = keys(false, down && self.isOnGround() && self.isInSneakingPose(), true);
        return Result.GOING;
    }

    /** Whether a click would put a block into a cell: next to what is clicked, or in place of grass there. */
    private boolean fills(BlockHitResult hit, BlockPos cell) {
        return hit.getBlockPos().equals(cell) || hit.getBlockPos().offset(hit.getSide()).equals(cell)
                && !world.getBlockState(hit.getBlockPos()).isReplaceable();
    }

    public static void place(MinecraftClient client, ClientPlayerEntity self, BlockHitResult hit) {
        client.interactionManager.interactBlock(self, Hand.MAIN_HAND, hit);
        self.swingHand(Hand.MAIN_HAND);
    }

    private Result digDown(MinecraftClient client, ClientPlayerEntity self, Pace pace, BlockPos block) {
        input = SNEAK;
        if (Digging.isOpen(world, block)) {
            letGo(client);
            return Result.GOING; // Falling.
        }
        if (!scaffold.contains(block) || !Digging.isFloor(world, block.down())) {
            letGo(client);
            return Result.FAILED;
        }
        dig(client, self, pace, block);
        return Result.GOING;
    }

    /** Digs a block with the attack key. Returns false if it can't be seen from here. */
    public boolean dig(MinecraftClient client, ClientPlayerEntity self, Pace pace, BlockPos block) {
        input = SNEAK;
        Vec3d spot = visibleSpot(world, self, self.getEyePos(), block);
        if (spot == null) {
            letGo(client);
            return false;
        }
        int tool = Digging.toolFor(self, world.getBlockState(block));
        if (tool >= 0) {
            self.getInventory().setSelectedSlot(tool);
        }
        if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(block)) {
            client.options.attackKey.setPressed(true);
            digging = true;
        } else {
            letGo(client);
            Vec3d way = spot.subtract(self.getEyePos()).normalize();
            pace.turn(self, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.asin(way.y)));
        }
        return true;
    }

    public static boolean canSee(ClientWorld world, ClientPlayerEntity self, Vec3d eye, BlockPos block) {
        return visibleSpot(world, self, eye, block) != null;
    }

    /** A point to look at on a block that nothing hides, or null. */
    static Vec3d visibleSpot(ClientWorld world, ClientPlayerEntity self, Vec3d eye, BlockPos block) {
        double reach = self.getBlockInteractionRange() - 0.1;
        for (Direction side : Direction.values()) {
            Vec3d spot = Vec3d.ofCenter(block).add(Vec3d.of(side.getVector()).multiply(0.45));
            if (eye.squaredDistanceTo(spot) < reach * reach) {
                BlockHitResult hit = world.raycast(new RaycastContext(eye, spot, RaycastContext.ShapeType.OUTLINE,
                        RaycastContext.FluidHandling.NONE, self));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(block)) {
                    return spot;
                }
            }
        }
        return null;
    }

    public void letGo(MinecraftClient client) {
        if (digging) {
            digging = false;
            client.options.attackKey.setPressed(false);
        }
    }
}
