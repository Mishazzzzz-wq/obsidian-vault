package dev.voidvisuals.mine;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/** What Auto Miner and Base Hunter may walk through, stand on and dig, and which tool it digs with. */
public final class Digging {
    /** Tools with fewer uses left than this are put aside. */
    private static final int KEEP_USES = 10;

    private Digging() {
    }

    /** A cell the player's body can be in without digging. */
    public static boolean isOpen(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.getCollisionShape(world, pos).isEmpty() && state.getFluidState().isEmpty()
                && !state.isIn(BlockTags.FIRE) && !state.isIn(BlockTags.PORTALS) && !state.isOf(Blocks.COBWEB)
                && !state.isOf(Blocks.SWEET_BERRY_BUSH) && !state.isOf(Blocks.POWDER_SNOW) && !state.isOf(Blocks.WITHER_ROSE);
    }

    /** A safe, full floor to stand on. */
    public static boolean isFloor(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        return state.isSideSolidFullSquare(world, pos, Direction.UP) && !state.isOf(Blocks.MAGMA_BLOCK);
    }

    /** Whether lava is right beside a cell, so a step there is too risky. */
    public static boolean isBesideLava(World world, BlockPos pos) {
        for (Direction side : Direction.Type.HORIZONTAL) {
            if (world.getFluidState(pos.offset(side)).isIn(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }

    /** Whether a block can be dug without letting lava or water in, or breaking a chest or other container. */
    public static boolean canDig(World world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.getHardness(world, pos) < 0 || state.hasBlockEntity() || !state.getFluidState().isEmpty()) {
            return false;
        }
        for (Direction side : Direction.Type.HORIZONTAL) {
            if (!world.getFluidState(pos.offset(side)).isEmpty()) {
                return false;
            }
        }
        // Sand and gravel above come down too, along with whatever they hold back.
        BlockPos.Mutable above = pos.mutableCopy().move(Direction.UP);
        while (world.getBlockState(above).getBlock() instanceof FallingBlock) {
            above.move(Direction.UP);
        }
        return world.getFluidState(above).isEmpty();
    }

    /** The hotbar slot that digs a block fastest and still gets its drop, or -1 if no tool does. */
    public static int toolFor(PlayerEntity player, BlockState state) {
        int best = -1;
        float bestSpeed = 0;
        int selected = player.getInventory().getSelectedSlot();
        for (int i = 0; i < 9; i++) {
            ItemStack stack = player.getInventory().getStack(i);
            float speed = stack.getMiningSpeedMultiplier(state);
            if ((state.isToolRequired() && !stack.isSuitableFor(state)) || isWornOut(stack)) {
                continue;
            }
            // Between equals, stay on the item in hand.
            if (speed > bestSpeed || (speed == bestSpeed && i == selected)) {
                best = i;
                bestSpeed = speed;
            }
        }
        return best;
    }

    static boolean isWornOut(ItemStack stack) {
        return stack.isDamageable() && stack.getMaxDamage() - stack.getDamage() < KEEP_USES;
    }

    /** About how many ticks a block takes with the best tool, without counting Efficiency. */
    public static double ticks(PlayerEntity player, BlockState state, float hardness) {
        int tool = toolFor(player, state);
        return tool < 0 ? hardness * 100
                : hardness * 30 / player.getInventory().getStack(tool).getMiningSpeedMultiplier(state);
    }
}
