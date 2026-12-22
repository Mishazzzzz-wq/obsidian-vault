package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.ai.BaseAi;
import dev.voidvisuals.ai.BlockKinds;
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
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Looks for places worth a closer look (chunk marks or containers close together), counts what is around them and
 * lets the {@link BaseAi} judge whether they are a base of a wanted type.
 */
final class BaseDetector {
    /** Chunks this far apart still belong to one place. */
    private static final int REACH = 2;
    /** A place that was turned down is only looked at again when it shows this many times as much. */
    private static final double MORE = 1.5;

    /**
     * Something that may be a base. {@code things} are its containers, furnaces and other blocks with contents, and
     * {@code sure} is how sure the AI is of a base of a wanted type, in percent.
     */
    record Place(ChunkPos chunk, BlockPos middle, List<BlockPos> things, int marks, int sure, String type, String contents) {
    }

    /** The types of base the AI knows. */
    enum BaseType {
        SMP("smp", "SMP base"), MEDIA("media", "Gambling or media base"), FARM("farm", "Automated farm"), STASH("stash", "Stash");

        private final int answer;
        private final String label;

        BaseType(String name, String label) {
            this.answer = List.of(BaseAi.answers()).indexOf(name);
            this.label = label;
        }
    }

    /** For each of the {@link BlockKinds}, which input of the AI it is. */
    private static final int[] INPUT = BlockKinds.names().stream().mapToInt(name -> List.of(BaseAi.inputs()).indexOf(name)).toArray();
    private static final int VILLAGERS = List.of(BaseAi.inputs()).indexOf("villagers");
    /** How the inputs of the AI are called on screen, where their own name isn't clear. */
    private static final Map<String, String> LABELS = Map.of("redstone", "redstone parts", "games", "droppers, lamps and note blocks",
            "storage", "chests and barrels", "shulkers", "shulker boxes", "workshop", "furnaces and work blocks", "farms", "farm blocks",
            "show", "glass, concrete and other building blocks", "rare", "blocks that rarely generate");

    private final ChunkFinder[] finders;
    /** How much each turned down place showed then. */
    private final Long2IntOpenHashMap turnedDown = new Long2IntOpenHashMap();

    private final Set<BaseType> wanted;

    BaseDetector(Set<BaseType> wanted, ChunkFinder... finders) {
        this.wanted = wanted;
        this.finders = finders;
    }

    /** The most promising new place in the loaded chunks. Null if there is none, or the AI is less sure than needed. */
    Place find(ClientWorld world, BlockPos start, int ignore, int marksNeeded, int containersNeeded, int sureNeeded) {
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
        Place place = judge(world, best, start, ignore, bestMarks);
        if (place.sure >= sureNeeded) {
            return place;
        }
        turnedDown.put(best.toLong(), bestAmount);
        return null;
    }

    /** Leaves a place alone unless much more shows up there. */
    void turnDown(Place place) {
        turnedDown.put(place.chunk.toLong(), amount(place.marks, place.things.size()));
    }

    private static int amount(int marks, int containers) {
        return marks * 4 + containers;
    }

    /** Judges a place again, now that more of it may have loaded. */
    Place again(ClientWorld world, Place place, BlockPos start, int ignore) {
        return judge(world, place.chunk, start, ignore, place.marks);
    }

    private Place judge(ClientWorld world, ChunkPos middle, BlockPos start, int ignore, int marks) {
        double[] counts = new double[BaseAi.inputs().length];
        List<BlockPos> things = new ArrayList<>();
        for (ChunkPos pos : around(middle)) {
            WorldChunk chunk = world.getChunkManager().getWorldChunk(pos.x, pos.z);
            if (chunk == null || !isFar(pos, start, ignore)) {
                continue;
            }
            ChunkSection[] sections = chunk.getSectionArray();
            for (int i = 0; i < sections.length; i++) {
                ChunkSection section = sections[i];
                if (!section.isEmpty() && section.hasAny(BlockKinds::counts) && !isStructure(chunk, chunk.sectionIndexToCoord(i), section)) {
                    section.getBlockStateContainer().count((state, count) -> BlockKinds.each(state, kind -> {
                        if (INPUT[kind] >= 0) {
                            counts[INPUT[kind]] += count;
                        }
                    }));
                }
            }
            for (BlockEntity entity : chunk.getBlockEntities().values()) {
                BlockPos at = entity.getPos();
                if (!isStructure(chunk, at.getY() >> 4, chunk.getSection(chunk.getSectionIndex(at.getY())))) {
                    things.add(at);
                }
            }
        }
        for (Entity entity : world.getEntities()) {
            if (entity instanceof VillagerEntity && entity.getChunkPos().getChebyshevDistance(middle) <= REACH && isFar(entity.getChunkPos(), start, ignore)) {
                counts[VILLAGERS]++;
            }
        }
        double[] answers = BaseAi.judge(counts);
        BaseType type = null;
        for (BaseType one : wanted) {
            type = type == null || answers[one.answer] > answers[type.answer] ? one : type;
        }
        // With every type wanted, a base that fits none of them well is still a base.
        double sure = wanted.size() == BaseType.values().length ? Math.max(answers[0], answers[type.answer]) : answers[type.answer];
        List<String> contents = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > 0) {
                contents.add((int) counts[i] + " " + LABELS.getOrDefault(BaseAi.inputs()[i], BaseAi.inputs()[i]));
            }
        }
        return new Place(middle, middle(world, middle, things), things, marks, (int) (sure * 100),
                answers[type.answer] >= 0.5 ? type.label : "Base", String.join(", ", contents));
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
