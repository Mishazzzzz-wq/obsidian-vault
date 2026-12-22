package dev.voidvisuals.schematic;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A schematic at its place in the world. */
public final class Blueprint {
    public final Schematic schematic;
    public final BlockPos min;
    public final BlockPos max;
    /** The places to click a block into, from the bottom up. Second halves of doors and beds come by themselves. */
    public final List<BlockPos> order;
    /** Places for water, also below water plants, from the top down: what flows down from one bucket fills the rest. */
    public final List<BlockPos> water;
    /** Blocks that no item places, such as lava, fire and flowers in pots. */
    public final int leftOut;
    private final LongOpenHashSet waterSet = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<BlockState> wanted = new Long2ObjectOpenHashMap<>();

    public Blueprint(Schematic schematic, BlockPos min) {
        this.schematic = schematic;
        this.min = min;
        this.max = min.add(schematic.sizeX() - 1, schematic.sizeY() - 1, schematic.sizeZ() - 1);
        List<BlockPos> places = new ArrayList<>();
        List<BlockPos> wet = new ArrayList<>();
        int skipped = 0;
        for (Schematic.Cell cell : schematic.cells()) {
            BlockPos pos = min.add(cell.x(), cell.y(), cell.z());
            BlockState state = cell.state();
            if (state.isOf(Blocks.FARMLAND) || state.isOf(Blocks.DIRT_PATH)) {
                state = Blocks.DIRT.getDefaultState();
            }
            if (isWaterPlant(state) || state.isOf(Blocks.WATER) || state.isOf(Blocks.BUBBLE_COLUMN)) {
                if (state.isOf(Blocks.WATER) && !state.getFluidState().isStill()) {
                    continue; // Comes by itself.
                }
                wet.add(pos);
                if (!isWaterPlant(state)) {
                    wanted.put(pos.asLong(), Blocks.WATER.getDefaultState());
                    continue;
                }
            }
            boolean second = isSecondHalf(state);
            if (!second && (state.getBlock() instanceof FluidBlock || !(item(state) instanceof BlockItem))) {
                skipped++;
                continue;
            }
            wanted.put(pos.asLong(), state);
            if (!second) {
                places.add(pos);
            }
        }
        places.sort(Comparator.comparingInt(BlockPos::getY));
        order = List.copyOf(places);
        wet.sort(Comparator.comparingInt(BlockPos::getY).reversed());
        water = List.copyOf(wet);
        wet.forEach(p -> waterSet.add(p.asLong()));
        leftOut = skipped;
    }

    static boolean isKelp(BlockState state) {
        return state.isOf(Blocks.KELP) || state.isOf(Blocks.KELP_PLANT);
    }

    private static boolean isWaterPlant(BlockState state) {
        return isKelp(state) || state.isOf(Blocks.SEAGRASS) || state.isOf(Blocks.TALL_SEAGRASS);
    }

    /** The item that places a block. */
    public static Item item(BlockState state) {
        return isKelp(state) ? Items.KELP : state.getBlock().asItem();
    }

    private static boolean isSecondHalf(BlockState state) {
        return state.contains(Properties.DOUBLE_BLOCK_HALF) && state.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                || state.getBlock() instanceof BedBlock && state.get(BedBlock.PART) == BedPart.HEAD
                || state.isOf(Blocks.PISTON_HEAD);
    }

    /** What belongs at a place, or null for nothing. */
    public BlockState at(BlockPos pos) {
        return wanted.get(pos.asLong());
    }

    public boolean isWater(BlockPos pos) {
        return waterSet.contains(pos.asLong());
    }

    /** Whether the schematic has a block above a place, so it will be inside. */
    public boolean isCovered(BlockPos pos) {
        if (pos.getX() < min.getX() || pos.getX() > max.getX() || pos.getZ() < min.getZ() || pos.getZ() > max.getZ()) {
            return false;
        }
        BlockPos.Mutable above = pos.mutableCopy();
        for (int y = Math.max(pos.getY() + 1, min.getY()); y <= max.getY(); y++) {
            BlockState state = at(above.setY(y));
            if (state != null && state.getFluidState().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
