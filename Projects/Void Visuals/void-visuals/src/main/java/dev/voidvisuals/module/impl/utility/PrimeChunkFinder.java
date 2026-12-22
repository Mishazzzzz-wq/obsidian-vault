package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.StainedGlassBlock;
import net.minecraft.registry.Registries;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Marks chunks that very likely hold a base or farm, by the blocks people build them from. Stricter than
 * {@link SusChunkFinder}: besides reaching the needed amount, a chunk must show several different signs.
 *
 * <p>Many of these blocks also generate in villages, trial chambers and ancient cities. The default amounts are
 * above what villages contain in one chunk. Below Y 0, nothing counts near the deep dark or between the tuff
 * bricks of a trial chamber.
 */
public final class PrimeChunkFinder extends ChunkFinder {
    static final int REDSTONE = 0;
    static final int HOPPERS = 1;
    static final int STORAGE = 2;
    static final int WORKSHOP = 3;
    static final int FARMS = 4;
    static final int BUILDING = 5;
    static final int KIND_COUNT = 6;
    /** The share of its amount a sign must reach to count as one of the signs needed. */
    private static final double PRESENT = 0.25;

    /** The sign each block belongs to. */
    private static final Map<Block, Integer> KINDS = new IdentityHashMap<>();

    static {
        put(REDSTONE, Blocks.PISTON, Blocks.STICKY_PISTON, Blocks.OBSERVER, Blocks.REPEATER, Blocks.COMPARATOR, Blocks.REDSTONE_WIRE,
                Blocks.REDSTONE_BLOCK, Blocks.REDSTONE_TORCH, Blocks.REDSTONE_WALL_TORCH, Blocks.REDSTONE_LAMP, Blocks.DISPENSER,
                Blocks.DROPPER, Blocks.CRAFTER, Blocks.TARGET, Blocks.DAYLIGHT_DETECTOR, Blocks.NOTE_BLOCK, Blocks.POWERED_RAIL,
                Blocks.DETECTOR_RAIL, Blocks.ACTIVATOR_RAIL, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK);
        put(HOPPERS, Blocks.HOPPER);
        put(STORAGE, Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL, Blocks.ENDER_CHEST);
        put(WORKSHOP, Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER, Blocks.CRAFTING_TABLE, Blocks.ENCHANTING_TABLE,
                Blocks.BREWING_STAND, Blocks.BEACON, Blocks.GRINDSTONE, Blocks.STONECUTTER, Blocks.SMITHING_TABLE,
                Blocks.CARTOGRAPHY_TABLE, Blocks.LOOM, Blocks.FLETCHING_TABLE, Blocks.LECTERN, Blocks.JUKEBOX,
                Blocks.RESPAWN_ANCHOR, Blocks.LODESTONE);
        put(FARMS, Blocks.FARMLAND, Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS, Blocks.MELON_STEM,
                Blocks.ATTACHED_MELON_STEM, Blocks.PUMPKIN_STEM, Blocks.ATTACHED_PUMPKIN_STEM, Blocks.NETHER_WART,
                Blocks.HAY_BLOCK, Blocks.COMPOSTER, Blocks.BEEHIVE, Blocks.DRIED_KELP_BLOCK);
        put(BUILDING, Blocks.GLASS, Blocks.TINTED_GLASS, Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK, Blocks.DIAMOND_BLOCK,
                Blocks.EMERALD_BLOCK, Blocks.NETHERITE_BLOCK, Blocks.SCAFFOLDING, Blocks.IRON_TRAPDOOR, Blocks.IRON_DOOR);
        for (Block block : Registries.BLOCK) {
            if (block instanceof ShulkerBoxBlock) {
                put(STORAGE, block);
            } else if (block instanceof AnvilBlock || block instanceof BedBlock) {
                put(WORKSHOP, block);
            } else if (block instanceof StainedGlassBlock || Registries.BLOCK.getId(block).getPath().endsWith("_concrete")) {
                put(BUILDING, block);
            }
        }
    }

    private static void put(int kind, Block... blocks) {
        for (Block block : blocks) {
            KINDS.put(block, kind);
        }
    }

    private final NumberSetting signsNeeded = addSetting(new NumberSetting("Signs Needed",
            "How many different signs below a chunk must show. Higher: fewer marks, surer ones", 2, 1, 6, 1));
    /** In the order of the constants above. */
    private final List<Sign> signs = List.of(
            new Sign("Redstone", "Pistons, sticky pistons, observers, repeaters, comparators, dust, lamps, powered rails and more", 16, 128),
            new Sign("Hoppers", "Item sorters and farms use many", 5, 64),
            new Sign("Storage", "Chests, barrels, ender chests and shulker boxes", 12, 128),
            new Sign("Workshop", "Furnaces, blast furnaces, smokers, anvils, enchanting tables, beds and other work blocks", 10, 128),
            new Sign("Farms", "Farmland, crops, nether wart, hay, composters and beehives", 160, 512),
            new Sign("Building", "Glass, concrete, scaffolding, iron doors and metal blocks", 48, 512));

    public PrimeChunkFinder() {
        super("Prime Chunk Finder", "Marks chunks that very likely hold a base or farm (like X-ray: check server rules)");
        addMarkerSettings(68, 0xFF3BE36A);
    }

    @Override
    protected double score(WorldChunk chunk) {
        // End cities have chests, shulker boxes and much glass, so those say nothing in the End.
        boolean end = chunk.getWorld().getRegistryKey() == World.END;
        int[] counts = new int[signs.size()];
        int[] deep = new int[signs.size()];
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = 0; i < sections.length; i++) {
            ChunkSection section = sections[i];
            boolean underground = chunk.sectionIndexToCoord(i) < 0;
            if (!section.isEmpty() && section.hasAny(PrimeChunkFinder::isSign)
                    && !(underground && section.hasAny(state -> state.isOf(Blocks.TUFF_BRICKS)))) {
                int[] into = underground ? deep : counts;
                section.getBlockStateContainer().count((state, count) -> {
                    Integer kind = KINDS.get(state.getBlock());
                    if (kind != null) {
                        into[kind] += count;
                    }
                });
            }
        }
        double score = score(counts, deep, end);
        // Ancient cities are full of redstone. Only looked up for chunks that would be marked.
        if (score > 0 && anyOf(deep)) {
            if (!hasNeighbors(chunk)) {
                return UNKNOWN;
            }
            if (isNearDeepDark(chunk)) {
                score = score(counts, new int[deep.length], end);
            }
        }
        return score;
    }

    private double score(int[] counts, int[] deep, boolean end) {
        double score = 0;
        int shown = 0;
        for (int kind = 0; kind < counts.length; kind++) {
            if (end && (kind == STORAGE || kind == BUILDING)) {
                continue;
            }
            double share = signs.get(kind).score(counts[kind] + deep[kind]);
            score += share;
            if (share >= PRESENT) {
                shown++;
            }
        }
        return shown >= signsNeeded.get() ? score : 0;
    }

    private static boolean anyOf(int[] counts) {
        for (int count : counts) {
            if (count > 0) {
                return true;
            }
        }
        return false;
    }

    /** The sign a block belongs to, or -1. */
    static int kindOf(BlockState state) {
        return KINDS.getOrDefault(state.getBlock(), -1);
    }

    static boolean isSign(BlockState state) {
        return KINDS.containsKey(state.getBlock());
    }
}
