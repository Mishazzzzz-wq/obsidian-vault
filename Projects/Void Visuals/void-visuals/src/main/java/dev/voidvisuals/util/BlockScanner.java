package dev.voidvisuals.util;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.function.Predicate;

/**
 * Finds blocks matching a predicate in a cube around the player, a few horizontal layers per tick,
 * so the cost is spread out. Results lag by at most one sweep (under a second).
 * Reads only blocks the client already has loaded, the same data the world renderer draws.
 */
public final class BlockScanner {
    private final Predicate<BlockState> predicate;
    private final int layersPerTick;
    private final BlockPos.Mutable cursor = new BlockPos.Mutable();
    private LongArrayList building = new LongArrayList();
    private LongArrayList found = new LongArrayList();
    private int radius;
    private int layer;
    private int centerX;
    private int centerY;
    private int centerZ;
    private boolean started;

    public BlockScanner(Predicate<BlockState> predicate, int layersPerTick) {
        this.predicate = predicate;
        this.layersPerTick = layersPerTick;
    }

    public void tick(ClientWorld world, BlockPos center, int radius) {
        if (!started || radius != this.radius) {
            this.radius = radius;
            restart(center);
            started = true;
        }
        int size = radius * 2 + 1;
        for (int n = 0; n < layersPerTick; n++) {
            int y = centerY - radius + layer;
            if (y >= world.getBottomY() && y < world.getTopYInclusive() + 1) {
                for (int dx = 0; dx < size; dx++) {
                    for (int dz = 0; dz < size; dz++) {
                        cursor.set(centerX - radius + dx, y, centerZ - radius + dz);
                        if (predicate.test(world.getBlockState(cursor))) {
                            building.add(cursor.asLong());
                        }
                    }
                }
            }
            layer++;
            if (layer >= size) {
                LongArrayList done = building;
                building = found;
                found = done;
                building.clear();
                restart(center);
                return;
            }
        }
    }

    private void restart(BlockPos center) {
        layer = 0;
        centerX = center.getX();
        centerY = center.getY();
        centerZ = center.getZ();
    }

    /** Positions from the last finished sweep, as {@link BlockPos#asLong()} values. */
    public LongList results() {
        return found;
    }

    public void clear() {
        found.clear();
        building.clear();
        started = false;
    }
}
