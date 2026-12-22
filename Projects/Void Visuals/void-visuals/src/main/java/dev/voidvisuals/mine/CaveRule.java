package dev.voidvisuals.mine;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * Keeps a tunnel out of caves, mineshafts, water and lava: a place counts as open if air or fluid that the tunnel
 * didn't make is within a block of it. Whoever starts in the open may walk out of it, but not back in.
 */
public final class CaveRule implements MinePlanner.Rule {
    /** Extra cost of each place on the way out of a cave, so the way out is short. */
    private static final double IN_CAVE = 100;

    private final ClientWorld world;
    /** Cells the tunnel itself opened. */
    private final LongOpenHashSet dug = new LongOpenHashSet();
    private final Long2BooleanOpenHashMap known = new Long2BooleanOpenHashMap();

    public CaveRule(ClientWorld world) {
        this.world = world;
    }

    /** Remembers the cells a path opens, and forgets what was looked up, because blocks change. */
    public void open(List<BlockPos> path) {
        for (int i = 0; i < path.size(); i++) {
            BlockPos pos = path.get(i);
            dug.add(pos.asLong());
            dug.add(pos.up().asLong());
            if (i > 0) {
                MinePlanner.cells(path.get(i - 1), pos).forEach(cell -> dug.add(cell.asLong()));
            }
        }
        known.clear();
    }

    @Override
    public double cost(BlockPos from, BlockPos to) {
        if (!isOpen(to)) {
            return 0;
        }
        return isOpen(from) ? IN_CAVE : Double.POSITIVE_INFINITY;
    }

    private boolean isOpen(BlockPos feet) {
        return known.computeIfAbsent(feet.asLong(), key -> {
            for (BlockPos cell : BlockPos.iterate(feet.add(-1, -1, -1), feet.add(1, 2, 1))) {
                BlockState state = world.getBlockState(cell);
                if ((state.isAir() || !state.getFluidState().isEmpty()) && !dug.contains(cell.asLong())) {
                    return true;
                }
            }
            return false;
        });
    }
}
