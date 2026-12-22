package dev.voidvisuals.mine;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** Finds the nearest wanted block in the loaded chunks. */
public final class BlockFinder {
    private record Candidate(ChunkSection section, int x, int y, int z, double distance) {
    }

    private BlockFinder() {
    }

    /** The nearest block within {@code range} of {@code from}, or null. */
    public static BlockPos nearest(ClientWorld world, BlockPos from, int range, Predicate<BlockState> wanted, Predicate<BlockPos> allowed) {
        List<Candidate> sections = new ArrayList<>();
        for (int cx = from.getX() - range >> 4; cx <= from.getX() + range >> 4; cx++) {
            for (int cz = from.getZ() - range >> 4; cz <= from.getZ() + range >> 4; cz++) {
                WorldChunk chunk = world.getChunkManager().getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                ChunkSection[] all = chunk.getSectionArray();
                for (int i = 0; i < all.length; i++) {
                    // Only asks the section's palette, so sections without the block cost next to nothing.
                    if (all[i].isEmpty() || !all[i].hasAny(wanted)) {
                        continue;
                    }
                    int x = cx << 4;
                    int y = ChunkSectionPos.getBlockCoord(chunk.sectionIndexToCoord(i));
                    int z = cz << 4;
                    double distance = squared(gap(from.getX(), x)) + squared(gap(from.getY(), y)) + squared(gap(from.getZ(), z));
                    sections.add(new Candidate(all[i], x, y, z, distance));
                }
            }
        }
        sections.sort(Comparator.comparingDouble(Candidate::distance));
        BlockPos best = null;
        double bestDistance = (double) range * range + 1;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (Candidate c : sections) {
            if (c.distance() >= bestDistance) {
                break;
            }
            for (int i = 0; i < 4096; i++) {
                pos.set(c.x() + (i & 15), c.y() + (i >> 8), c.z() + (i >> 4 & 15));
                double distance = pos.getSquaredDistance(from);
                if (distance < bestDistance && wanted.test(c.section().getBlockState(i & 15, i >> 8, i >> 4 & 15)) && allowed.test(pos)) {
                    best = pos.toImmutable();
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    /** How far a coordinate is from the 16 blocks starting at {@code start}. */
    private static int gap(int value, int start) {
        return Math.max(0, Math.max(start - value, value - start - 15));
    }

    private static double squared(double v) {
        return v * v;
    }
}
