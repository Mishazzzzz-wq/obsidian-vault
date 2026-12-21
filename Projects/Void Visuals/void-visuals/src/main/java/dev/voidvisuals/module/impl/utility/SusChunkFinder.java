package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.render.world.WorldDraw;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.AmethystClusterBlock;
import net.minecraft.block.AnvilBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.KelpBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeKeys;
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
 * <p>Off by default: like X-ray, it uses blocks you can't see. A few chunks are checked each tick, going round
 * the loaded area again and again. Sections without any of these blocks are skipped by their palette.
 */
public final class SusChunkFinder extends Module {
    private static final int CHUNKS_PER_TICK = 4;
    private static final int KELP_FULLY_GROWN = 25;
    /** The Sensitivity at which each sign's own amount is exactly enough. */
    private static final double NORMAL_SENSITIVITY = 5;

    /** Blocks in no overworld or nether structure or terrain. (Hoppers, repeaters and the like do generate.) */
    private static final Set<Block> PLAYER_BLOCKS = Set.of(Blocks.ENDER_CHEST, Blocks.BEACON, Blocks.ENCHANTING_TABLE,
            Blocks.OBSERVER, Blocks.CRAFTER, Blocks.PISTON, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK, Blocks.NETHERITE_BLOCK,
            Blocks.RESPAWN_ANCHOR, Blocks.LODESTONE, Blocks.CONDUIT, Blocks.POWERED_RAIL, Blocks.JUKEBOX,
            Blocks.SCAFFOLDING, Blocks.DRIED_KELP_BLOCK);

    private final NumberSetting sensitivity = addSetting(new NumberSetting("Sensitivity",
            "Higher: more chunks, more false marks. 5 uses the amounts below, 10 needs half, 1 needs five times as much", 5, 1, 10, 1));
    private final Sign kelp = new Sign("Kelp", "Fully grown kelp: the chunk was loaded for a while", 8, 64);
    private final Sign vines = new Sign("Vines", "Very long vines: the chunk was loaded for a while", 3, 32);
    private final NumberSetting vineLength = addSetting(new NumberSetting("Vine Length",
            "How long a vine must be to count. Natural ones rarely pass 16", 20, 8, 64, 1).suffix(" blocks"));
    private final Sign amethyst = new Sign("Amethyst", "Geodes where nearly every crystal is fully grown", 10, 64);
    private final Sign deepslate = new Sign("Deepslate", "Deepslate lying on its side: placed by a player", 6, 64);
    private final Sign sculk = new Sign("Sculk", "Sculk away from the deep dark: placed, or from a mob farm", 10, 64);
    private final Sign playerBlocks = new Sign("Player Blocks", "Blocks that never generate, like beacons, pistons and shulker boxes", 3, 32);
    private final NumberSetting height = addSetting(new NumberSetting("Marker Height", "The Y level the markers are drawn at", 64, -64, 320, 4));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Marker color", 0xFFFF3B5C));

    /** Marked chunks of the current world, kept after they unload. */
    private final LongOpenHashSet found = new LongOpenHashSet();
    private ClientWorld world;
    private int cursor;

    /** One thing to look for: a switch, and the amount that marks a chunk by itself at normal sensitivity. */
    private final class Sign {
        final BooleanSetting on;
        final NumberSetting amount;

        Sign(String name, String description, int defaultAmount, int max) {
            on = addSetting(new BooleanSetting(name, description, true));
            amount = addSetting(new NumberSetting(name + " Amount", "How many are enough to mark a chunk", defaultAmount, 1, max, 1));
            amount.visibleWhen(on::get);
        }

        double score(int count) {
            return on.get() ? count / amount.get() : 0;
        }
    }

    public SusChunkFinder() {
        super("Sus Chunk Finder", "Marks chunks with signs of player bases (like X-ray: check server rules)", Category.UTILITY, false);
        vineLength.visibleWhen(vines.on::get);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    @Override
    protected void onDisable() {
        found.clear();
        world = null;
    }

    @Override
    public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != world) {
            world = mc.world;
            found.clear();
            cursor = 0;
        }
        int radius = mc.options.getClampedViewDistance() + 1;
        int side = radius * 2 + 1;
        ChunkPos center = mc.player.getChunkPos();
        int scanned = 0;
        for (int looked = 0; looked < side * side && scanned < CHUNKS_PER_TICK; looked++) {
            cursor = (cursor + 1) % (side * side);
            WorldChunk chunk = world.getChunkManager().getWorldChunk(center.x - radius + cursor % side, center.z - radius + cursor / side);
            if (chunk != null) {
                scan(chunk);
                scanned++;
            }
        }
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

    private void scan(WorldChunk chunk) {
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
        if (n.sculk > 0 && sculk.on.get() && isAwayFromDeepDark(chunk.getPos())) {
            score += sculk.score(n.sculk);
        }
        // End cities generate with ender chests and shulker boxes.
        if (world.getRegistryKey() != World.END) {
            score += playerBlocks.score(n.playerBlocks);
        }

        long key = chunk.getPos().toLong();
        if (score * sensitivity.get() >= NORMAL_SENSITIVITY) {
            found.add(key);
        } else {
            found.remove(key);
        }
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

    /** Sculk patches spill into the next chunk, so the neighbors must be loaded and free of deep dark too. */
    private boolean isAwayFromDeepDark(ChunkPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                WorldChunk chunk = world.getChunkManager().getWorldChunk(pos.x + dx, pos.z + dz);
                if (chunk == null) {
                    return false;
                }
                for (ChunkSection section : chunk.getSectionArray()) {
                    if (section.getBiomeContainer().hasAny(biome -> biome.matchesKey(BiomeKeys.DEEP_DARK))) {
                        return false;
                    }
                }
            }
        }
        return true;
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

    private static boolean isPlayerBlock(BlockState state) {
        Block block = state.getBlock();
        return PLAYER_BLOCKS.contains(block) || block instanceof ShulkerBoxBlock || block instanceof AnvilBlock;
    }

    private void render(WorldDraw d) {
        if (found.isEmpty() || world != MinecraftClient.getInstance().world) {
            return;
        }
        double y = height.get();
        int edge = color.resolved();
        int fill = ColorUtil.fade(edge, 0.25f);
        VertexConsumer faces = d.xrayColor();
        for (long key : found) {
            int x = ChunkPos.getPackedX(key) << 4;
            int z = ChunkPos.getPackedZ(key) << 4;
            d.quad(faces, x, y, z, x, y, z + 16, x + 16, y, z + 16, x + 16, y, z, fill, fill, fill, fill);
        }
        VertexConsumer lines = d.xrayLines();
        for (long key : found) {
            int x = ChunkPos.getPackedX(key) << 4;
            int z = ChunkPos.getPackedZ(key) << 4;
            d.line(lines, x, y, z, x + 16, y, z, edge, 2f);
            d.line(lines, x + 16, y, z, x + 16, y, z + 16, edge, 2f);
            d.line(lines, x + 16, y, z + 16, x, y, z + 16, edge, 2f);
            d.line(lines, x, y, z + 16, x, y, z, edge, 2f);
        }
    }
}
