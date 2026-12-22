package dev.voidvisuals.schematic;

import dev.voidvisuals.mixin.BlockItemAccessor;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.FluidFillable;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.block.enums.Attachment;
import net.minecraft.block.enums.ChestType;
import net.minecraft.block.enums.SlabType;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.item.VerticallyAttachableBlockItem;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.List;
import java.util.Set;

/**
 * Finds where to stand and click so that a block lands the way a schematic wants it. It asks the game's own placing rules
 * what a click would give, so stairs, logs, slabs and the rest need no rules of their own. Always for a sneaking player.
 */
public final class Placing {
    public static final double SNEAK_EYE = 1.27;
    private static final double SNEAK_HEIGHT = 1.5;
    private static final Direction[] SIDES =
            {Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
    /** Points on a face. Off the middle, because the half that is clicked decides about stairs and slabs. */
    private static final double[][] SPOTS = {{0.5, 0.3}, {0.5, 0.7}, {0.25, 0.25}, {0.75, 0.25}, {0.25, 0.75}, {0.75, 0.75}};

    /** Several of these go into one place, one click each. */
    private static final Set<IntProperty> COUNTS = Set.of(Properties.LAYERS, Properties.CANDLES, Properties.PICKLES,
            Properties.EGGS, Properties.FLOWER_AMOUNT, Properties.SEGMENT_AMOUNT);
    /** What depends on the click. The rest follows from the blocks around or from later use. */
    private static final Set<Property<?>> MATTERS = Set.of(Properties.FACING, Properties.HORIZONTAL_FACING, Properties.HOPPER_FACING,
            Properties.AXIS, Properties.HORIZONTAL_AXIS, Properties.BLOCK_HALF, Properties.DOOR_HINGE, Properties.BLOCK_FACE,
            Properties.ROTATION, Properties.HANGING, Properties.ORIENTATION, Properties.VERTICAL_DIRECTION);
    private static final List<BooleanProperty> FACES = List.of(Properties.UP, Properties.DOWN, Properties.NORTH,
            Properties.SOUTH, Properties.EAST, Properties.WEST);

    public enum Status { DONE, MISSING, BLOCKED }

    public record Aim(float yaw, float pitch) {
    }

    private Placing() {
    }

    public static Status status(World world, BlockPos pos, BlockState wanted) {
        BlockState have = world.getBlockState(pos);
        if (fits(world, pos, wanted, have, true)) {
            return Status.DONE;
        }
        return have.isReplaceable() || fits(world, pos, wanted, have, false) ? Status.MISSING : Status.BLOCKED;
    }

    /** Whether a block is what is wanted, or, if not {@code finished}, on the way there: one slab of two, one candle of three. */
    private static boolean fits(World world, BlockPos pos, BlockState wanted, BlockState have, boolean finished) {
        if (Blueprint.isKelp(wanted)) {
            return Blueprint.isKelp(have);
        }
        if (!have.isOf(wanted.getBlock())) {
            return false;
        }
        for (Property<?> p : MATTERS) {
            if (wanted.contains(p) && !wanted.get(p).equals(have.get(p))) {
                return false;
            }
        }
        for (IntProperty p : COUNTS) {
            if (wanted.contains(p) && (finished ? !wanted.get(p).equals(have.get(p)) : have.get(p) > wanted.get(p))) {
                return false;
            }
        }
        if (wanted.contains(Properties.SLAB_TYPE)) {
            SlabType type = wanted.get(Properties.SLAB_TYPE);
            if (type != have.get(Properties.SLAB_TYPE) && (finished || type != SlabType.DOUBLE)) {
                return false;
            }
        }
        if (wanted.contains(Properties.ATTACHMENT) && attachment(wanted) != attachment(have)) {
            return false;
        }
        if (!finished && wanted.contains(Properties.CHEST_TYPE) && !joins(world, pos, wanted, have)) {
            return false;
        }
        if (wanted.getBlock() instanceof VineBlock || wanted.getBlock() instanceof MultifaceBlock) {
            for (BooleanProperty p : FACES) {
                // Vines find their top side by themselves.
                if (wanted.contains(p) && p != Properties.UP && (finished ? wanted.get(p) && !have.get(p) : have.get(p) && !wanted.get(p))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Bells hang on one wall until the other is there. */
    private static Attachment attachment(BlockState state) {
        Attachment a = state.get(Properties.ATTACHMENT);
        return a == Attachment.DOUBLE_WALL ? Attachment.SINGLE_WALL : a;
    }

    /** The first half of a double chest is single; the second must join it. */
    private static boolean joins(World world, BlockPos pos, BlockState wanted, BlockState have) {
        ChestType type = wanted.get(Properties.CHEST_TYPE);
        if (type == have.get(Properties.CHEST_TYPE)) {
            return true;
        }
        return type != ChestType.SINGLE && have.get(Properties.CHEST_TYPE) == ChestType.SINGLE
                && !world.getBlockState(pos.offset(ChestBlock.getFacing(wanted))).isOf(wanted.getBlock());
    }

    /**
     * Whether the way you look decides how a block lands, up and down included. The server uses the head's direction for
     * these, which is a tick behind the player's, so a click right after turning would come out wrong.
     */
    public static boolean followsHead(BlockState wanted, ItemStack stack) {
        return wanted.contains(Properties.FACING) || wanted.contains(Properties.ORIENTATION) || wanted.contains(Properties.BLOCK_FACE)
                || wanted.contains(Properties.HANGING) || stack.getItem() instanceof VerticallyAttachableBlockItem;
    }

    /** Another candle, sea pickle or turtle egg only goes onto the first ones without sneaking. */
    public static boolean isUpright(World world, BlockPos cell) {
        BlockState have = world.getBlockState(cell);
        return !have.contains(Properties.LAYERS) && COUNTS.stream().anyMatch(have::contains);
    }

    /** How many items a place takes. */
    public static int clicks(BlockState wanted) {
        for (IntProperty p : COUNTS) {
            if (wanted.contains(p)) {
                return wanted.get(p);
            }
        }
        return wanted.contains(Properties.SLAB_TYPE) && wanted.get(Properties.SLAB_TYPE) == SlabType.DOUBLE ? 2 : 1;
    }

    /** Water to the brim: a source, or water coming down from one. Kelp grows in both. */
    public static boolean isFull(World world, BlockPos pos) {
        FluidState fluid = world.getFluidState(pos);
        return fluid.isIn(FluidTags.WATER) && fluid.getLevel() == 8;
    }

    /** Whether there is anything to click a block onto. */
    public static boolean hasSupport(World world, BlockPos cell) {
        if (!world.getBlockState(cell).isReplaceable()) {
            return true; // More of the same goes on what is there.
        }
        for (Direction side : SIDES) {
            if (isClickable(world, cell.offset(side))) {
                return true;
            }
        }
        return false;
    }

    /** Whether one of the blocks around a cell can be clicked to place a block the wanted way, seen from wherever. */
    public static boolean canWork(World world, PlayerEntity self, BlockPos cell, BlockState wanted, ItemStack stack) {
        if (!world.getBlockState(cell).isReplaceable()) {
            return true;
        }
        for (Direction side : SIDES) {
            if (isClickable(world, cell.offset(side)) && worksOn(world, self, cell, side, wanted, stack)) {
                return true;
            }
        }
        return false;
    }

    /** The same for one side, as if there were a block to click on it. */
    public static boolean worksOn(World world, PlayerEntity self, BlockPos cell, Direction side, BlockState wanted, ItemStack stack) {
        for (double[] spot : SPOTS) {
            Vec3d in = new Vec3d(spot[0], spot[1], spot[0]);
            double at = side.getDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            Vec3d point = Vec3d.of(cell).add(in.withAxis(side.getAxis(), at));
            BlockHitResult hit = new BlockHitResult(point, side.getOpposite(), cell, false);
            for (int yaw = 0; yaw < 360; yaw += 90) {
                for (int pitch = -60; pitch <= 60; pitch += 60) {
                    if (gives(world, self, hit, yaw, pitch, cell, wanted, stack)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isClickable(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return !state.isReplaceable() && !state.getOutlineShape(world, pos).isEmpty();
    }

    /** Where to look from {@code feet} to place a block, or null if it can't be done from there. */
    public static Aim solve(World world, PlayerEntity self, Vec3d feet, BlockPos cell, BlockState wanted, ItemStack stack) {
        Vec3d eye = feet.add(0, isUpright(world, cell) ? self.getEyeHeight(EntityPose.STANDING) : SNEAK_EYE, 0);
        double reach = self.getBlockInteractionRange() - 0.1;
        // The far corner of a cell is at most this much further than its near side.
        if (eye.squaredDistanceTo(Vec3d.ofCenter(cell)) > (reach + 0.9) * (reach + 0.9) || !hasRoom(world, self, feet, cell, wanted)) {
            return null;
        }
        for (Direction side : SIDES) {
            // Only faces turned this way can be seen.
            double plane = Vec3d.ofCenter(cell).add(Vec3d.of(side.getVector()).multiply(0.5)).getComponentAlongAxis(side.getAxis());
            double before = (plane - eye.getComponentAlongAxis(side.getAxis())) * side.getDirection().offset();
            if (before > 0 && isClickable(world, cell.offset(side))) {
                Aim aim = onFace(world, self, eye, reach, cell, cell.offset(side), new Box(cell), side, wanted, stack);
                if (aim != null) {
                    return aim;
                }
            }
        }
        VoxelShape own = world.getBlockState(cell).getOutlineShape(world, cell);
        if (!own.isEmpty()) {
            for (Direction side : SIDES) {
                Aim aim = onFace(world, self, eye, reach, cell, cell, own.getBoundingBox().offset(cell), side, wanted, stack);
                if (aim != null) {
                    return aim;
                }
            }
        }
        return null;
    }

    private static Aim onFace(World world, PlayerEntity self, Vec3d eye, double reach, BlockPos cell, BlockPos clicked, Box box,
                              Direction side, BlockState wanted, ItemStack stack) {
        boolean far = side.getDirection() == Direction.AxisDirection.POSITIVE;
        for (double[] spot : SPOTS) {
            double x = box.minX + box.getLengthX() * spot[0];
            double y = box.minY + box.getLengthY() * spot[1];
            double z = box.minZ + box.getLengthZ() * (side.getAxis() == Direction.Axis.X ? spot[0] : spot[1]);
            Vec3d point = switch (side.getAxis()) {
                case X -> new Vec3d(far ? box.maxX : box.minX, y, z);
                case Y -> new Vec3d(x, far ? box.maxY : box.minY, z);
                case Z -> new Vec3d(x, y, far ? box.maxZ : box.minZ);
            };
            Vec3d way = point.subtract(eye).normalize();
            BlockHitResult hit = world.raycast(new RaycastContext(eye, eye.add(way.multiply(reach)),
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, self));
            if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(clicked)) {
                continue;
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            float pitch = (float) -Math.toDegrees(Math.asin(way.y));
            if (gives(world, self, hit, yaw, pitch, cell, wanted, stack)) {
                return new Aim(yaw, pitch);
            }
        }
        return null;
    }

    /** Whether a click there, looking that way, brings a cell closer to what is wanted. */
    public static boolean gives(World world, PlayerEntity self, BlockHitResult hit, float yaw, float pitch, BlockPos cell,
                                BlockState wanted, ItemStack stack) {
        if (stack.isOf(Items.WATER_BUCKET)) {
            // Water would go into a fence or stairs instead of beside them.
            return hit.getBlockPos().offset(hit.getSide()).equals(cell)
                    && !(world.getBlockState(hit.getBlockPos()).getBlock() instanceof FluidFillable);
        }
        ItemPlacementContext context = new Sneaking(self, stack, hit, !isUpright(world, cell));
        if (!context.getBlockPos().equals(cell) || !context.canPlace()) {
            return false;
        }
        // Many blocks ask the player which way they look.
        float realYaw = self.getYaw();
        float realPitch = self.getPitch();
        self.setYaw(yaw);
        self.setPitch(pitch);
        BlockState result;
        try {
            // Torches, signs and heads: the item decides between floor and wall. For the rest the block does, and the
            // item would also refuse because of a player who is still standing there.
            result = stack.getItem() instanceof VerticallyAttachableBlockItem item
                    ? ((BlockItemAccessor) item).vv$placementState(context) : Block.getBlockFromItem(stack.getItem()).getPlacementState(context);
        } finally {
            self.setYaw(realYaw);
            self.setPitch(realPitch);
        }
        if (result == null || !result.canPlaceAt(world, cell)
                || result.getBlock() instanceof FallingBlock && FallingBlock.canFallThrough(world.getBlockState(cell.down()))) {
            return false;
        }
        return wanted == null || fits(world, cell, wanted, result, false);
    }

    /** Whether the player's body would be in the way. */
    public static boolean hasRoom(World world, PlayerEntity self, Vec3d feet, BlockPos cell, BlockState wanted) {
        double half = self.getWidth() / 2 - 1e-4;
        Box body = new Box(feet.x - half, feet.y + 1e-4, feet.z - half, feet.x + half, feet.y + SNEAK_HEIGHT, feet.z + half);
        if (wanted == null) {
            return !body.intersects(new Box(cell));
        }
        VoxelShape shape = wanted.getCollisionShape(world, cell);
        return shape.isEmpty() || !body.intersects(shape.getBoundingBox().offset(cell));
    }

    /** Sneaking keeps chests and doors shut and doesn't join chests that belong apart. */
    private static final class Sneaking extends ItemPlacementContext {
        private final boolean sneaking;

        Sneaking(PlayerEntity player, ItemStack stack, BlockHitResult hit, boolean sneaking) {
            super(player, Hand.MAIN_HAND, stack, hit);
            this.sneaking = sneaking;
        }

        @Override
        public boolean shouldCancelInteraction() {
            return sneaking;
        }
    }
}
