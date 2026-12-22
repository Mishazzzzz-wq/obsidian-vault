package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.KelpBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.Set;

/**
 * Marks chunks where players have probably built or stayed. Each sign can be switched off and has an amount
 * that is enough to mark a chunk alone; smaller amounts of several signs add up. Sensitivity scales all of them.
 * <ul>
 *   <li>Kelp: generates at age 20 to 23 and only reaches 25 in a chunk that was loaded for a while.
 *   <li>Vines: grow longer than they generate, for the same reason.
 *   <li>Amethyst: generates as a mix of sizes, and turns into nearly all full clusters.
 *   <li>Deepslate: terrain only generates it upright, but players place it any way round.
 *   <li>Sculk: only generates in and right next to the deep dark; elsewhere it was placed or grown by a mob farm.
 *   <li>Player blocks: never generate, such as beacons, pistons and shulker boxes.
 * </ul>
 *
 * <p>Off by default: like X-ray, it uses blocks you can't see. Sections without any of these blocks are skipped by
 * their palette.
 */
public final class SusChunkFinder extends ChunkFinder {
    private static final int KELP_FULLY_GROWN = 25;

    /** Blocks in no overworld or nether structure or terrain. (Hoppers, repeaters and the like do generate.) */
    private static final Set<Block> PLAYER_BLOCKS = Set.of(Blocks.ENDER_CHEST, Blocks.BEACON, Blocks.ENCHANTING_TABLE,
            Blocks.OBSERVER, Blocks.CRAFTER, Blocks.PISTON, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK, Blocks.NETHERITE_BLOCK,
            Blocks.RESPAWN_ANCHOR, Blocks.LODESTONE, Blocks.CONDUIT, Blocks.POWERED_RAIL, Blocks.JUKEBOX,
            Blocks.SCAFFOLDING, Blocks.DRIED_KELP_BLOCK);

    private final Sign kelp = new Sign("Kelp", "Fully grown kelp: the chunk was loaded for a while", 8, 64);
    private final Sign vines = new Sign("Vines", "Very long vines: the chunk was loaded for a while", 3, 32);
    private final NumberSetting vineLength = addSetting(new NumberSetting("Vine Length",
            "How long a vine must be to count. Natural ones rarely pass 16", 20, 8, 64, 1).suffix(" blocks"));
    private final Sign amethyst = new Sign("Amethyst", "Geodes where nearly every crystal is fully grown", 10, 64);
    private final Sign deepslate = new Sign("Deepslate", "Deepslate lying on its side: placed by a player", 6, 64);
    private final Sign sculk = new Sign("Sculk", "Sculk away from the deep dark: placed, or from a mob farm", 10, 64);
    private final Sign playerBlocks = new Sign("Player Blocks", "Blocks that never generate, like beacons, pistons and shulker boxes", 3, 32);

    public SusChunkFinder() {
        super("Sus Chunk Finder", "Marks chunks with signs of player bases (like X-ray: check server rules)");
        vineLength.visibleWhen(vines.on::get);
        addMarkerSettings(64, 0xFFFF3B5C);
    }

    /** What one chunk contains, added up over its sections. */
    private static final class Counts {
        int kelpTops;
        int grownKelp;
        int longVines;
        int crystals;
        int grownCrystals;
        int deepslate;
        int sculk;
        int playerBlocks;
    }

    @Override
    protected double score(WorldChunk chunk) {
        Counts n = new Counts();
        // Length so far of the vine in each column, carried down from section to section.
        int[] vineRuns = null;
        ChunkSection[] sections = chunk.getSectionArray();
        for (int i = sections.length - 1; i >= 0; i--) {
            ChunkSection section = sections[i];
            if (!section.isEmpty() && section.hasAny(SusChunkFinder::isTrace)) {
                section.getBlockStateContainer().count((state, count) -> add(n, state, count));
            }
            if (vines.on.get() && !section.isEmpty() && section.hasAny(state -> state.isOf(Blocks.VINE))) {
                if (vineRuns == null) {
                    vineRuns = new int[256];
                }
                n.longVines += countLongVines(section, vineRuns);
            } else {
                vineRuns = null;
            }
        }

        double score = deepslate.score(n.deepslate);
        // At least half, because kelp that reached the surface stops growing at any age.
        if (n.grownKelp * 2 >= n.kelpTops) {
            score += kelp.score(n.grownKelp);
        }
        score += vines.score(n.longVines);
        // Geodes generate with about a quarter of their crystals fully grown.
        if (n.grownCrystals * 5 >= n.crystals * 4) {
            score += amethyst.score(n.grownCrystals);
        }
        if (n.sculk > 0 && sculk.on.get()) {
            if (!hasNeighbors(chunk)) {
                return UNKNOWN;
            }
            if (!isNearDeepDark(chunk)) {
                score += sculk.score(n.sculk);
            }
        }
        // End cities generate with ender chests and shulker boxes.
        if (chunk.getWorld().getRegistryKey() != World.END) {
            score += playerBlocks.score(n.playerBlocks);
        }
        return score;
    }

    private static void add(Counts n, BlockState state, int count) {
        if (isSidewaysDeepslate(state)) {
            n.deepslate += count;
        } else if (state.isOf(Blocks.KELP)) {
            n.kelpTops += count;
            if (state.get(KelpBlock.AGE) >= KELP_FULLY_GROWN) {
                n.grownKelp += count;
            }
        } else if (isCrystal(state)) {
            n.crystals += count;
            if (state.isOf(Blocks.AMETHYST_CLUSTER)) {
                n.grownCrystals += count;
            }
        } else if (state.isOf(Blocks.SCULK)) {
            n.sculk += count;
        } else if (isPlayerBlock(state)) {
            n.playerBlocks += count;
        }
    }

    /** Vines that reach the wanted length inside this section, each counted once. */
    private int countLongVines(ChunkSection section, int[] runs) {
        int wanted = (int) Math.round(vineLength.get());
        int longVines = 0;
        for (int y = 15; y >= 0; y--) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int column = z << 4 | x;
                    if (!section.getBlockState(x, y, z).isOf(Blocks.VINE)) {
                        runs[column] = 0;
                    } else if (++runs[column] == wanted) {
                        longVines++;
                    }
                }
            }
        }
        return longVines;
    }

    private static boolean isTrace(BlockState state) {
        return isSidewaysDeepslate(state) || state.isOf(Blocks.KELP) || isCrystal(state) || state.isOf(Blocks.SCULK)
                || isPlayerBlock(state);
    }

    private static boolean isCrystal(BlockState state) {
        return state.getBlock() instanceof AmethystClusterBlock;
    }

    private static boolean isSidewaysDeepslate(BlockState state) {
        return state.isOf(Blocks.DEEPSLATE) && state.get(PillarBlock.AXIS) != Direction.Axis.Y;
    }

    /** Whether the block never generates (except in End cities). */
    private static boolean isPlayerBlock(BlockState state) {
        Block block = state.getBlock();
        return PLAYER_BLOCKS.contains(block) || block instanceof ShulkerBoxBlock || block instanceof AnvilBlock;
    }
}
