package dev.voidvisuals.geode;

import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/**
 * Finds geode blocks in the loaded chunks around the player without touching the render thread's
 * frame time:
 *
 * <ol>
 *   <li>Main thread, per chunk: ask each 16³ section's palette whether it can hold a geode block at
 *       all ({@link ChunkSection#hasAny}, a palette check, not a block loop). Most sections can't,
 *       and cost nothing more. Sections that can are copied.</li>
 *   <li>Scan thread: read the copies block by block, store the hits per chunk, and rebuild the
 *       {@link GeodeMesh} once the queue of scans is drained.</li>
 * </ol>
 *
 * A chunk is scanned once and cached until it changes: a block update touching a geode block marks
 * it dirty, and a reloaded chunk (a different chunk object) is scanned again. Chunks out of range are
 * dropped. At most {@link #SNAPSHOTS_PER_TICK} chunks are copied per tick, nearest first.
 */
public final class GeodeScanner {
    public static final byte BUDDING = 0;
    public static final byte AMETHYST = 1;
    public static final byte CRYSTAL = 2;
    public static final byte CALCITE = 3;
    public static final byte BASALT = 4;
    /** Cap on highlighted blocks (calcite-rich mountains): past it, further blocks are left out. */
    public static final int MAX_BLOCKS = 40_000;
    private static final int SNAPSHOTS_PER_TICK = 12;
    private static final GeodeScanner INSTANCE = new GeodeScanner();

    /** Which blocks count, from the module's settings. */
    public record Filter(boolean calcite, boolean basalt) {
        int kind(BlockState state) {
            Block b = state.getBlock();
            if (b == Blocks.BUDDING_AMETHYST) {
                return BUDDING;
            }
            if (b == Blocks.AMETHYST_BLOCK) {
                return AMETHYST;
            }
            if (b == Blocks.AMETHYST_CLUSTER || b == Blocks.LARGE_AMETHYST_BUD
                    || b == Blocks.MEDIUM_AMETHYST_BUD || b == Blocks.SMALL_AMETHYST_BUD) {
                return CRYSTAL;
            }
            if (calcite && b == Blocks.CALCITE) {
                return CALCITE;
            }
            if (basalt && b == Blocks.SMOOTH_BASALT) {
                return BASALT;
            }
            return -1;
        }
    }

    private record SectionCopy(int sectionY, PalettedContainer<BlockState> states) {
    }

    private record ChunkHits(long[] positions, byte[] kinds) {
    }

    // Main thread.
    private ClientWorld world;
    private Filter filter;
    private Predicate<BlockState> matches = s -> false;
    private final Long2ObjectOpenHashMap<WorldChunk> scanned = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet dirty = new LongOpenHashSet();
    private int ticks;

    // Scan thread (only touched by tasks on the worker).
    private final Long2ObjectOpenHashMap<ChunkHits> hits = new Long2ObjectOpenHashMap<>();

    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "VV Geode Scan");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private final AtomicInteger generation = new AtomicInteger();
    private final AtomicBoolean rebuildQueued = new AtomicBoolean();
    private volatile GeodeMesh mesh = GeodeMesh.EMPTY;

    private GeodeScanner() {
    }

    public static GeodeScanner get() {
        return INSTANCE;
    }

    /** The latest finished mesh (render thread). */
    public GeodeMesh mesh() {
        return mesh;
    }

    /** Called every client tick while the module is on. */
    public void tick(MinecraftClient client, int range, Filter f) {
        ClientWorld w = client.world;
        if (w == null || client.player == null) {
            reset();
            return;
        }
        if (w != world || !f.equals(filter)) {
            reset();
            world = w;
            filter = f;
            matches = s -> f.kind(s) >= 0;
        }
        int pcx = client.player.getBlockX() >> 4;
        int pcz = client.player.getBlockZ() >> 4;
        int r = Math.max(1, (range + 15) >> 4);
        if (ticks++ % 20 == 0) {
            dropOutOfRange(pcx, pcz, r);
        }
        // Nearest first: rings around the player's chunk.
        int budget = SNAPSHOTS_PER_TICK;
        budget = visit(w, pcx, pcz, budget);
        for (int d = 1; d <= r && budget > 0; d++) {
            for (int i = -d; i <= d && budget > 0; i++) {
                budget = visit(w, pcx + i, pcz - d, budget);
                budget = visit(w, pcx + i, pcz + d, budget);
            }
            for (int i = -d + 1; i < d && budget > 0; i++) {
                budget = visit(w, pcx - d, pcz + i, budget);
                budget = visit(w, pcx + d, pcz + i, budget);
            }
        }
    }

    /** A block changed in the client world (main thread): rescan its chunk if a geode block is involved. */
    public void onBlockChange(ClientWorld w, BlockPos pos, BlockState newState) {
        if (w != world || filter == null) {
            return;
        }
        if (filter.kind(newState) >= 0 || filter.kind(w.getBlockState(pos)) >= 0) {
            long key = ChunkPos.toLong(pos.getX() >> 4, pos.getZ() >> 4);
            if (scanned.containsKey(key)) {
                dirty.add(key);
            }
        }
    }

    /** Forgets everything (module off, world change, filter change). */
    public void reset() {
        if (world == null && scanned.isEmpty()) {
            return;
        }
        int gen = generation.incrementAndGet();
        world = null;
        filter = null;
        scanned.clear();
        dirty.clear();
        mesh = GeodeMesh.EMPTY;
        worker.execute(() -> {
            if (gen == generation.get()) {
                hits.clear();
                mesh = GeodeMesh.EMPTY;
            }
        });
    }

    private int visit(ClientWorld w, int cx, int cz, int budget) {
        long key = ChunkPos.toLong(cx, cz);
        WorldChunk chunk = w.getChunkManager().getChunk(cx, cz, ChunkStatus.FULL, false);
        WorldChunk known = scanned.get(key);
        if (chunk == null) {
            if (known != null) {
                scanned.remove(key);
                dirty.remove(key);
                remove(key);
            }
            return budget;
        }
        if (known == chunk && !dirty.contains(key)) {
            return budget;
        }
        scanned.put(key, chunk);
        dirty.remove(key);
        snapshot(chunk, key);
        return budget - 1;
    }

    private void dropOutOfRange(int pcx, int pcz, int r) {
        var it = scanned.long2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Long2ObjectMap.Entry<WorldChunk> e = it.next();
            long key = e.getLongKey();
            if (Math.abs(ChunkPos.getPackedX(key) - pcx) > r + 1 || Math.abs(ChunkPos.getPackedZ(key) - pcz) > r + 1) {
                it.remove();
                dirty.remove(key);
                remove(key);
            }
        }
    }

    /** Copies the sections that may hold geode blocks and hands them to the scan thread. */
    private void snapshot(WorldChunk chunk, long key) {
        ChunkSection[] sections = chunk.getSectionArray();
        List<SectionCopy> copies = new ArrayList<>(2);
        for (int i = 0; i < sections.length; i++) {
            ChunkSection s = sections[i];
            if (s == null || s.isEmpty() || !s.hasAny(matches)) {
                continue;
            }
            copies.add(new SectionCopy(chunk.sectionIndexToCoord(i), s.getBlockStateContainer().copy()));
        }
        int gen = generation.get();
        Filter f = filter;
        int baseX = ChunkPos.getPackedX(key) << 4;
        int baseZ = ChunkPos.getPackedZ(key) << 4;
        worker.execute(() -> {
            if (gen != generation.get()) {
                return;
            }
            ChunkHits found = scan(copies, f, baseX, baseZ);
            ChunkHits old = found == null ? hits.remove(key) : hits.put(key, found);
            if (found != null || old != null) {
                queueRebuild(gen);
            }
        });
    }

    private void remove(long key) {
        int gen = generation.get();
        worker.execute(() -> {
            if (gen == generation.get() && hits.remove(key) != null) {
                queueRebuild(gen);
            }
        });
    }

    /** Scan thread: every block of the copied sections. */
    private static ChunkHits scan(List<SectionCopy> copies, Filter f, int baseX, int baseZ) {
        if (copies.isEmpty()) {
            return null;
        }
        LongArrayList pos = new LongArrayList();
        ByteArrayList kinds = new ByteArrayList();
        for (SectionCopy c : copies) {
            int baseY = c.sectionY() << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        int kind = f.kind(c.states().get(x, y, z));
                        if (kind >= 0) {
                            pos.add(BlockPos.asLong(baseX + x, baseY + y, baseZ + z));
                            kinds.add((byte) kind);
                        }
                    }
                }
            }
        }
        return pos.isEmpty() ? null : new ChunkHits(pos.toLongArray(), kinds.toByteArray());
    }

    /** Scan thread: one rebuild after the scans queued before it. */
    private void queueRebuild(int gen) {
        if (!rebuildQueued.compareAndSet(false, true)) {
            return;
        }
        worker.execute(() -> {
            rebuildQueued.set(false);
            if (gen != generation.get()) {
                return;
            }
            Long2ByteOpenHashMap all = new Long2ByteOpenHashMap();
            all.defaultReturnValue((byte) -1);
            for (ChunkHits h : hits.values()) {
                for (int i = 0; i < h.positions().length && all.size() < MAX_BLOCKS; i++) {
                    all.put(h.positions()[i], h.kinds()[i]);
                }
            }
            GeodeMesh built = GeodeMesh.build(all);
            if (gen == generation.get()) {
                mesh = built;
            }
        });
    }
}
