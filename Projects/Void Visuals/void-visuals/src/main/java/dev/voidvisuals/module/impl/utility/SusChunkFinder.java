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
import net.minecraft.text.Text;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Marks chunks where players have probably built or stayed, by scoring three traces:
 * <ul>
 *   <li>deepslate lying on its side: terrain only generates it upright, but players place it any way round;
 *   <li>fully grown kelp: it generates at age 20 to 23 and only reaches 25 in a chunk that was loaded for a while;
 *   <li>blocks that never generate, such as beacons, pistons and shulker boxes.
 * </ul>
 *
 * <p>Off by default: like X-ray, it uses blocks you can't see. A few chunks are checked each tick, going round
 * the loaded area again and again. Sections without any of these blocks are skipped by their palette.
 */
public final class SusChunkFinder extends Module {
    private static final int CHUNKS_PER_TICK = 4;
    private static final int KELP_FULLY_GROWN = 25;
    /** Fewer grown kelp tops than this could be a few that players planted or passed by. */
    private static final int MIN_GROWN_KELP = 6;
    private static final int KELP_SCORE = 10;
    private static final int MAX_DEEPSLATE_SCORE = 10;
    private static final int PLAYER_BLOCK_SCORE = 2;
    private static final int MAX_PLAYER_BLOCK_SCORE = 20;

    /** Blocks in no overworld or nether structure or terrain. (Hoppers, repeaters and the like do generate.) */
    private static final Set<Block> PLAYER_BLOCKS = Set.of(Blocks.ENDER_CHEST, Blocks.BEACON, Blocks.ENCHANTING_TABLE,
            Blocks.OBSERVER, Blocks.CRAFTER, Blocks.PISTON, Blocks.SLIME_BLOCK, Blocks.HONEY_BLOCK, Blocks.NETHERITE_BLOCK,
            Blocks.RESPAWN_ANCHOR, Blocks.LODESTONE, Blocks.CONDUIT, Blocks.POWERED_RAIL, Blocks.JUKEBOX,
            Blocks.SCAFFOLDING, Blocks.DRIED_KELP_BLOCK);

    private final NumberSetting minScore = addSetting(new NumberSetting("Min Score",
            "Higher: fewer, surer chunks. Sideways deepslate gives 1 each, player blocks 2 each, grown kelp 10", 6, 1, 30, 1));
    private final BooleanSetting deepslate = addSetting(new BooleanSetting("Sideways Deepslate", "Count deepslate that was placed by a player", true));
    private final BooleanSetting kelp = addSetting(new BooleanSetting("Grown Kelp", "Count kelp that grew because the chunk stayed loaded", true));
    private final BooleanSetting playerBlocks = addSetting(new BooleanSetting("Player Blocks", "Count blocks that never generate naturally", true));
    private final BooleanSetting chat = addSetting(new BooleanSetting("Chat Message", "Tell you the place and the reason (only you see it)", true));
    private final NumberSetting height = addSetting(new NumberSetting("Marker Height", "The Y level the markers are drawn at", 64, -64, 320, 4));
    private final ColorSetting color = addSetting(new ColorSetting("Color", "Marker color", 0xFFFF3B5C));

    /** Marked chunks of the current world, kept after they unload. */
    private final LongOpenHashSet found = new LongOpenHashSet();
    private ClientWorld world;
    private int cursor;

    public SusChunkFinder() {
        super("Sus Chunk Finder", "Marks chunks with signs of player bases (like X-ray: check server rules)", Category.UTILITY, false);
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
                scan(mc, chunk);
                scanned++;
            }
        }
    }

    /** What one chunk contains, added up over its sections. */
    private static final class Counts {
        int deepslate;
        int kelpTops;
        int grownKelp;
        int playerBlocks;
    }

    private void scan(MinecraftClient mc, WorldChunk chunk) {
        // End cities generate with ender chests and shulker boxes.
        boolean countPlayerBlocks = playerBlocks.get() && world.getRegistryKey() != World.END;
        Counts n = new Counts();
        for (ChunkSection section : chunk.getSectionArray()) {
            if (section.isEmpty() || !section.hasAny(SusChunkFinder::isTrace)) {
                continue;
            }
            section.getBlockStateContainer().count((state, count) -> {
                if (isSidewaysDeepslate(state)) {
                    n.deepslate += count;
                } else if (state.isOf(Blocks.KELP)) {
                    n.kelpTops += count;
                    if (state.get(KelpBlock.AGE) >= KELP_FULLY_GROWN) {
                        n.grownKelp += count;
                    }
                } else if (isPlayerBlock(state)) {
                    n.playerBlocks += count;
                }
            });
        }

        int score = 0;
        List<String> reasons = new ArrayList<>(3);
        if (deepslate.get() && n.deepslate > 0) {
            score += Math.min(n.deepslate, MAX_DEEPSLATE_SCORE);
            reasons.add(n.deepslate + " sideways deepslate");
        }
        // At least half, because kelp that reached the surface stops growing at any age.
        if (kelp.get() && n.grownKelp >= MIN_GROWN_KELP && n.grownKelp * 2 >= n.kelpTops) {
            score += KELP_SCORE;
            reasons.add(n.grownKelp + " fully grown kelp");
        }
        if (countPlayerBlocks && n.playerBlocks > 0) {
            score += Math.min(n.playerBlocks * PLAYER_BLOCK_SCORE, MAX_PLAYER_BLOCK_SCORE);
            reasons.add(n.playerBlocks + (n.playerBlocks == 1 ? " player block" : " player blocks"));
        }

        ChunkPos pos = chunk.getPos();
        if (score < minScore.get()) {
            found.remove(pos.toLong());
        } else if (found.add(pos.toLong()) && chat.get() && !hasFoundNeighbor(pos)) {
            // One message per group of touching chunks, so a big base doesn't flood the chat.
            mc.inGameHud.getChatHud().addMessage(Text.literal("[Void] Sus chunk at X " + pos.getCenterX() + ", Z " + pos.getCenterZ()
                    + ": " + String.join(", ", reasons)));
        }
    }

    private boolean hasFoundNeighbor(ChunkPos pos) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if ((dx != 0 || dz != 0) && found.contains(ChunkPos.toLong(pos.x + dx, pos.z + dz))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isTrace(BlockState state) {
        return isSidewaysDeepslate(state) || state.isOf(Blocks.KELP) || isPlayerBlock(state);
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
