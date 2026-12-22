package dev.voidvisuals.mine;

import dev.voidvisuals.util.Aim;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.List;

/** Walks a planned path and digs what is in the way, with the attack key on whatever the crosshair is on. */
public final class PathDigger {
    public static final PlayerInput STAND = new PlayerInput(false, false, false, false, false, false, false);
    /** Close enough to the middle of a cell to go on to the next. */
    private static final double ARRIVED = 0.3;
    /** Ticks allowed for a step, on top of twice the digging time, before it counts as stuck. */
    private static final int STUCK = 80;

    public enum Result {
        GOING, ARRIVED,
        /** Something changed on the way: plan again from here. */
        CHANGED,
        STUCK
    }

    private List<BlockPos> path;
    private ClientWorld world;
    private PlayerInput input = STAND;
    private boolean digging;
    private int step;
    private int stepTicks;
    private double stepLimit;
    private BlockPos digCell;

    public void start(ClientWorld world, List<BlockPos> path) {
        this.world = world;
        this.path = path;
        step = 1;
        resetStep();
    }

    /** The movement keys for this tick. */
    public PlayerInput input() {
        return input;
    }

    /** Ticks spent on the current step. */
    public int waited() {
        return stepTicks;
    }

    /** One tick along the path: dig what's in the way of the next step, else walk it. */
    public Result follow(MinecraftClient client, ClientPlayerEntity self) {
        input = STAND;
        if (++stepTicks > stepLimit) {
            return Result.STUCK;
        }
        if (step >= path.size()) {
            return Result.ARRIVED;
        }
        BlockPos from = path.get(step - 1);
        BlockPos to = path.get(step);
        Vec3d middle = Vec3d.ofBottomCenter(to);
        double distance = Math.hypot(middle.x - self.getX(), middle.z - self.getZ());
        if (distance < ARRIVED && Math.abs(self.getY() - to.getY()) < 0.6 && self.isOnGround()) {
            step++;
            resetStep();
            return Result.GOING;
        }
        // Pushed off the way, or something changed.
        if (distance > 2 || self.getY() < Math.min(from.getY(), to.getY()) - 1 || !MinePlanner.isSafe(world, to)) {
            return Result.CHANGED;
        }
        boolean between = !self.getBlockPos().equals(from);
        for (BlockPos cell : MinePlanner.cells(from, to)) {
            if (!Digging.isOpen(world, cell)) {
                if (between && !self.isOnGround()) {
                    letGo(client);
                    return Result.GOING;
                }
                return dig(client, self, cell, from);
            }
        }
        letGo(client);
        walk(self, middle, to.getY() > self.getY() + 0.5);
        return Result.GOING;
    }

    /** Mines a block from the end of the path. */
    public Result digFromEnd(MinecraftClient client, ClientPlayerEntity self, BlockPos block) {
        return dig(client, self, block, path.getLast());
    }

    private void walk(ClientPlayerEntity self, Vec3d to, boolean up) {
        float yaw = (float) Math.toDegrees(Math.atan2(self.getX() - to.x, to.z - self.getZ()));
        Aim.turn(self, yaw, 20);
        boolean facing = Math.abs(MathHelper.wrapDegrees(yaw - self.getYaw())) < 30;
        input = new PlayerInput(facing, false, false, false, facing && up && self.isOnGround(), false, false);
    }

    /** Aims at a block and holds the attack key once the crosshair is on it. */
    private Result dig(MinecraftClient client, ClientPlayerEntity self, BlockPos cell, BlockPos standing) {
        if (!Digging.canDig(world, cell)) {
            return Result.CHANGED;
        }
        if (!cell.equals(digCell)) {
            digCell = cell;
            stepTicks = 0;
            BlockState state = world.getBlockState(cell);
            stepLimit = STUCK + 2 * Digging.ticks(self, state, state.getHardness(world, cell));
        }
        Vec3d spot = visibleSpot(self, cell);
        if (spot == null) {
            letGo(client);
            Vec3d middle = Vec3d.ofBottomCenter(standing);
            if (Math.hypot(middle.x - self.getX(), middle.z - self.getZ()) > 0.15) {
                walk(self, middle, false);
            }
            return Result.GOING;
        }
        int tool = Digging.toolFor(self, world.getBlockState(cell));
        if (tool >= 0) {
            self.getInventory().setSelectedSlot(tool);
        }
        Aim.at(self, spot);
        if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && (hit.getBlockPos().equals(cell) || Digging.isOpen(world, hit.getBlockPos()))) {
            client.options.attackKey.setPressed(true);
            digging = true;
        } else {
            letGo(client);
        }
        return Result.GOING;
    }

    /** A point on a block that can be hit from here, or null. Plants and torches in front don't count: they get dug too. */
    private Vec3d visibleSpot(ClientPlayerEntity self, BlockPos cell) {
        Vec3d eye = self.getEyePos();
        double reach = self.getBlockInteractionRange();
        Vec3d center = Vec3d.ofCenter(cell);
        for (double out : new double[]{0.45, 0.2}) {
            for (Direction side : Direction.values()) {
                Vec3d spot = center.add(Vec3d.of(side.getVector()).multiply(out));
                if (eye.squaredDistanceTo(spot) > reach * reach) {
                    continue;
                }
                BlockHitResult hit = world.raycast(new RaycastContext(eye, spot, RaycastContext.ShapeType.COLLIDER,
                        RaycastContext.FluidHandling.NONE, self));
                if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(cell)) {
                    return spot;
                }
            }
        }
        return null;
    }

    private void resetStep() {
        stepTicks = 0;
        stepLimit = STUCK;
        digCell = null;
    }

    /** Stops digging and walking. */
    public void letGo(MinecraftClient client) {
        input = STAND;
        if (digging) {
            digging = false;
            client.options.attackKey.setPressed(false);
        }
    }
}
