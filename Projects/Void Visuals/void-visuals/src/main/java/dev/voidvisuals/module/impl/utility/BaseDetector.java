package dev.voidvisuals.module.impl.utility;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Looks for places worth a closer look (chunk marks or containers close together) and rates them from 0 to 100 by
 * the blocks around: storage, workshops, redstone, farms and blocks that never generate.
 *
 * <p>The points were set on about 4,900 untouched chunks with villages, trial chambers, ancient cities, mineshafts
 * and more, where nothing got above 22.
 */
final class BaseDetector {
    /** Chunks this far apart still belong to one place. */
    private static final int REACH = 2;
    /** A place that was turned down is only looked at again when it shows this many times as much. */
    private static final double MORE = 1.5;

    /** Something that may be a base. {@code things} are its containers, furnaces and other blocks with contents. */
    record Place(BlockPos middle, List<BlockPos> things, int marks, int rating, String contents) {
    }

    private final ChunkFinder[] finders;
    /** How much each turned down place showed then. */
    private final Long2IntOpenHashMap turnedDown = new Long2IntOpenHashMap();

    BaseDetector(ChunkFinder... finders) {
        this.finders = finders;
    }

    /** Rates the most promising new place in the loaded chunks. Null if there is none, or it is rated too low. */
    Place find(ClientWorld world, BlockPos start, int ignore, int marksNeeded, int containersNeeded, int ratingNeeded) {
        Long2IntOpenHashMap containers = new Long2IntOpenHashMap();
        ChunkPos center = MinecraftClient.getInstance().player.getChunkPos();
        int radius = MinecraftClient.getInstance().options.getClampedViewDistance() + 1;
        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(x, z);
                int count = chunk == null || !isFar(chunk.getPos(), start, ignore) ? 0 : containers(chunk);
                // With the chunks around it, or half a room would be judged.
                if (count > 0 && ChunkFinder.hasNeighbors(chunk)) {
                    containers.put(chunk.getPos().toLong(), count);
                }
            }
        }
        LongOpenHashSet places = new LongOpenHashSet(containers.keySet());
        for (ChunkFinder finder : finders) {
            places.addAll(finder.found());
        }
        ChunkPos best = null;
        int bestMarks = 0;
        int bestAmount = 0;
        for (long key : places) {
            ChunkPos middle = new ChunkPos(key);
            int marks = 0;
            int stored = 0;
            int before = 0;
            for (ChunkPos pos : around(middle)) {
                before = Math.max(before, turnedDown.get(pos.toLong()));
                if (isFar(pos, start, ignore)) {
                    stored += containers.get(pos.toLong());
                    for (ChunkFinder finder : finders) {
                        marks += finder.found().contains(pos.toLong()) ? 1 : 0;
                    }
                }
            }
            int amount = amount(marks, stored);
            // Marks outlive their chunks, but only loaded ones can be looked at.
            WorldChunk loaded = world.getChunkManager().getWorldChunk(middle.x, middle.z);
            if ((marks >= marksNeeded || stored >= containersNeeded) && amount > before * MORE && amount > bestAmount
                    && loaded != null && ChunkFinder.hasNeighbors(loaded)) {
                best = middle;
                bestMarks = marks;
                bestAmount = amount;
            }
        }
        if (best == null) {
            return null;
        }
        Place place = rate(world, best, start, ignore, bestMarks);
        if (place.rating >= ratingNeeded) {
            return place;
        }
        turnedDown.put(best.toLong(), bestAmount);
        return null;
    }

    /** Leaves a place alone unless much more shows up there. */
    void turnDown(Place place) {
        turnedDown.put(new ChunkPos(place.middle).toLong(), amount(place.marks, place.things.size()));
    }

    private static int amount(int marks, int containers) {
        return marks * 4 + containers;
    }

    private static Place rate(ClientWorld world, ChunkPos middle, BlockPos start, int ignore, int marks) {
        int[] counts = new int[PrimeChunkFinder.KIND_COUNT];
        int rare = 0;
        boolean village = false;
        List<BlockPos> things = new ArrayList<>();
        for (ChunkPos pos : around(middle)) {
            WorldChunk chunk = world.getChunkManager().getWorldChunk(pos.x, pos.z);
            if (chunk == null || !isFar(pos, start, ignore)) {
                continue;
            }
            ChunkSection[] sections = chunk.getSectionArray();
            for (int i = 0; i < sections.length; i++) {
                ChunkSection section = sections[i];
                if (section.isEmpty() || !section.hasAny(state -> PrimeChunkFinder.isSign(state) || SusChunkFinder.isPlayerBlock(state)
                        || state.isOf(Blocks.BELL)) || isStructure(chunk, chunk.sectionIndexToCoord(i), section)) {
                    continue;
                }
                int[] found = new int[2];
                section.getBlockStateContainer().count((state, count) -> {
                    int kind = PrimeChunkFinder.kindOf(state);
                    if (kind >= 0) {
                        counts[kind] += count;
                    }
                    found[0] += SusChunkFinder.isPlayerBlock(state) ? count : 0;
                    found[1] += state.isOf(Blocks.BELL) ? count : 0;
                });
                rare += found[0];
                village |= found[1] > 0;
            }
            for (BlockEntity entity : chunk.getBlockEntities().values()) {
                BlockPos at = entity.getPos();
                if (!isStructure(chunk, at.getY() >> 4, chunk.getSection(chunk.getSectionIndex(at.getY())))) {
                    things.add(at);
                }
            }
        }
        int storage = counts[PrimeChunkFinder.STORAGE];
        int hoppers = counts[PrimeChunkFinder.HOPPERS];
        int redstone = counts[PrimeChunkFinder.REDSTONE];
        int workshop = counts[PrimeChunkFinder.WORKSHOP];
        int farms = counts[PrimeChunkFinder.FARMS];
        int building = counts[PrimeChunkFinder.BUILDING];
        double rating = Math.min(50, 1.25 * storage) + Math.min(25, 4 * rare) + Math.min(15, 1.5 * hoppers)
                + Math.min(10, 0.4 * redstone) + Math.min(15, workshop) + Math.min(10, 0.04 * farms)
                + Math.min(10, 0.1 * building) + Math.min(20, 8 * marks) - (village ? 30 : 0);
        List<String> contents = new ArrayList<>();
        add(contents, storage, "storage blocks");
        add(contents, hoppers, "hoppers");
        add(contents, redstone, "redstone parts");
        add(contents, workshop, "furnaces and work blocks");
        add(contents, farms, "farm blocks");
        add(contents, building, "building blocks");
        add(contents, rare, "blocks that never generate");
        return new Place(middle(world, middle, things), things, marks, (int) Math.clamp(Math.round(rating), 0, 100), String.join(", ", contents));
    }

    private static void add(List<String> list, int count, String what) {
        if (count > 0) {
            list.add(count + " " + what);
        }
    }

    /** The thing with the most others close by, or the surface if there are none. */
    private static BlockPos middle(ClientWorld world, ChunkPos chunk, List<BlockPos> things) {
        BlockPos best = null;
        int most = -1;
        // Enough of them to find the thick of it, without comparing thousands with each other.
        int skip = 1 + things.size() / 200;
        for (int i = 0; i < things.size(); i += skip) {
            int near = 0;
            for (int j = 0; j < things.size(); j += skip) {
                near += things.get(i).isWithinDistance(things.get(j), 8) ? 1 : 0;
            }
            if (near > most) {
                most = near;
                best = things.get(i);
            }
        }
        return best != null ? best : world.getTopPosition(Heightmap.Type.WORLD_SURFACE, chunk.getCenterAtY(0));
    }

    private static List<ChunkPos> around(ChunkPos middle) {
        return ChunkPos.stream(middle, REACH).toList();
    }

    private static boolean isFar(ChunkPos chunk, BlockPos start, int ignore) {
        return Math.hypot(chunk.getCenterX() - start.getX(), chunk.getCenterZ() - start.getZ()) >= ignore;
    }

    /** Whether a part of a chunk below Y 0 belongs to a trial chamber or ancient city, whose blocks say nothing. */
    private static boolean isStructure(WorldChunk chunk, int sectionY, ChunkSection section) {
        return sectionY < 0 && (section.hasAny(state -> state.isOf(Blocks.TUFF_BRICKS))
                || !ChunkFinder.hasNeighbors(chunk) || ChunkFinder.isNearDeepDark(chunk));
    }

    private static int containers(WorldChunk chunk) {
        // End cities have many.
        if (chunk.getBlockEntities().isEmpty() || chunk.getWorld().getRegistryKey() == World.END) {
            return 0;
        }
        int count = 0;
        Long2ObjectOpenHashMap<Boolean> structure = new Long2ObjectOpenHashMap<>();
        for (BlockEntity entity : chunk.getBlockEntities().values()) {
            if (entity instanceof ChestBlockEntity || entity instanceof BarrelBlockEntity || entity instanceof ShulkerBoxBlockEntity
                    || entity instanceof EnderChestBlockEntity || entity instanceof HopperBlockEntity) {
                int y = entity.getPos().getY();
                if (!structure.computeIfAbsent(y >> 4, k -> isStructure(chunk, y >> 4, chunk.getSection(chunk.getSectionIndex(y))))) {
                    count++;
                }
            }
        }
        return count;
    }
}
