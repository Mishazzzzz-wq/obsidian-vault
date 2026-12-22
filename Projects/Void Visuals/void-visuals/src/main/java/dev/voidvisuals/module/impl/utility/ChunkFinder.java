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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Marks chunks whose signs of players add up to enough. Each sign can be switched off and has an amount that is
 * enough by itself; Sensitivity scales all of them. A few chunks are checked each tick, going round the loaded
 * area again and again, and marks stay after a chunk unloads until the world changes.
 */
abstract class ChunkFinder extends Module {
    private static final int CHUNKS_PER_TICK = 4;
    /** The Sensitivity at which each sign's own amount is exactly enough. */
    private static final double NORMAL_SENSITIVITY = 5;

    private final NumberSetting sensitivity = addSetting(new NumberSetting("Sensitivity",
            "Higher: more chunks, more false marks. 5 uses the amounts below, 10 needs half, 1 needs five times as much", 5, 1, 10, 1));
    private NumberSetting height;
    private ColorSetting color;

    /** Marked chunks of the current world, kept after they unload. */
    private final LongOpenHashSet found = new LongOpenHashSet();
    private ClientWorld world;
    private int cursor;

    /** One thing to look for: a switch, and the amount that marks a chunk by itself at normal sensitivity. */
    protected final class Sign {
        final BooleanSetting on;
        final NumberSetting amount;

        Sign(String name, String description, int defaultAmount, int max) {
            on = addSetting(new BooleanSetting(name, description, true));
            amount = addSetting(new NumberSetting(name + " Amount", "How many are enough to mark a chunk", defaultAmount, 1, max, 1));
            amount.visibleWhen(on::get);
        }

        double score(double count) {
            return on.get() ? count / amount.get() : 0;
        }
    }

    protected ChunkFinder(String name, String description) {
        super(name, description, Category.UTILITY, false);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                render(e.draw);
            }
        });
    }

    /** Called last by each finder, so these come below its own settings. */
    protected final void addMarkerSettings(int defaultHeight, int defaultColor) {
        height = addSetting(new NumberSetting("Marker Height", "The Y level the markers are drawn at", defaultHeight, -64, 320, 4));
        color = addSetting(new ColorSetting("Color", "Marker color", defaultColor));
    }

    /** The score of a chunk that can't be judged until its neighbors load; a mark it has stays. */
    protected static final double UNKNOWN = Double.NaN;

    /** How sure we are about this chunk; 1 is just enough to mark it at normal sensitivity. Or {@link #UNKNOWN}. */
    protected abstract double score(WorldChunk chunk);

    @Override
    protected void onDisable() {
        clear();
    }

    @Override
    public void onTick() {
        scan();
    }

    /** Chunks marked so far. */
    final LongOpenHashSet found() {
        return found;
    }

    final void clear() {
        found.clear();
        world = null;
    }

    /** Checks the next few chunks. Base Hunter calls it too, when this module is off. */
    final void scan() {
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
                double score = score(chunk) * sensitivity.get();
                if (score >= NORMAL_SENSITIVITY) {
                    found.add(chunk.getPos().toLong());
                } else if (!Double.isNaN(score)) {
                    found.remove(chunk.getPos().toLong());
                }
                scanned++;
            }
        }
    }

    /** Whether all chunks around this one are loaded, which {@link #isNearDeepDark} needs. */
    protected static boolean hasNeighbors(WorldChunk middle) {
        ChunkPos pos = middle.getPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (MinecraftClient.getInstance().world.getChunkManager().getWorldChunk(pos.x + dx, pos.z + dz) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Looks at the neighbors too, because ancient cities and sculk patches spill into the next chunk. */
    protected static boolean isNearDeepDark(WorldChunk middle) {
        ChunkPos pos = middle.getPos();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                WorldChunk chunk = MinecraftClient.getInstance().world.getChunkManager().getWorldChunk(pos.x + dx, pos.z + dz);
                if (chunk == null) {
                    continue;
                }
                for (ChunkSection section : chunk.getSectionArray()) {
                    if (section.getBiomeContainer().hasAny(biome -> biome.matchesKey(BiomeKeys.DEEP_DARK))) {
                        return true;
                    }
                }
            }
        }
        return false;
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
