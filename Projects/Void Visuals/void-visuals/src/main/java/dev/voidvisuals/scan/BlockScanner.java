package dev.voidvisuals.scan;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.chunk.PalettedContainer;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

/**
 * Finds chosen blocks in the loaded chunks around the player without touching the render thread's
 * frame time:
 *
 * <ol>
 *   <li>Main thread, per chunk: ask each 16³ section's palette whether it can hold a wanted block at
 *       all ({@link ChunkSection#hasAny}, a palette check, not a block loop). Most sections can't,
 *       and cost nothing more. Sections that can are copied.</li>
 *   <li>Scan thread: read the copies block by block, store the hits per chunk, and rebuild the
 *       {@link BlockMesh} once the queue of scans is drained.</li>
 * </ol>
 *
 * A chunk is scanned once and cached until it changes: a block update touching a wanted block marks
 * it dirty, and a reloaded chunk (a different chunk object) is scanned again. Chunks out of range are
 * dropped. At most {@link #SNAPSHOTS_PER_TICK} chunks are copied per tick, nearest first.
 * Each module that scans owns one scanner, with its own thread.
 */
public final class BlockScanner {
    /** Cap on highlighted blocks: past it, the ones farthest from the player are left out. */
    public static final int MAX_BLOCKS = 40_000;
    private static final int SNAPSHOTS_PER_TICK = 12;

    /** Which blocks count. Needs a working {@code equals}: an unequal filter starts the scan over. */
    public interface Filter {
        /** A number from 0 to 2^20 - 1 for a wanted block (its meaning is the module's), or -1. */
        int kind(BlockState state);
    }

    private record SectionCopy(int sectionY, PalettedContainer<BlockState> states) {
    }

    /** The wanted blocks of one section: place in the section (12 bits, y z x) and kind above it. */
    private record SectionHits(int x, int y, int z, int[] packed) {
    }

    // Main thread.
    private ClientWorld world;
    private Filter filter;
    private Predicate<BlockState> matches = s -> false;
    private final Long2ObjectOpenHashMap<WorldChunk> scanned = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet dirty = new LongOpenHashSet();
    private int ticks;

    // Scan thread (only touched by tasks on the worker).
    private final Long2ObjectOpenHashMap<List<SectionHits>> hits = new Long2ObjectOpenHashMap<>();

    private final ExecutorService worker;
    private final BlockMesh.Rules rules;
    private final AtomicInteger generation = new AtomicInteger();
    private final AtomicBoolean rebuildQueued = new AtomicBoolean();
    private volatile BlockMesh mesh = BlockMesh.EMPTY;

    /** Section the player is in, and whether the last mesh left blocks out. */
    private volatile long center;
    private volatile boolean truncated;

    public BlockScanner(String threadName, BlockMesh.Rules rules) {
        this.rules = rules;
        this.worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, threadName);
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        });
    }

    /** The latest finished mesh (render thread). */
    public BlockMesh mesh() {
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
        long here = ChunkSectionPos.asLong(pcx, client.player.getBlockY() >> 4, pcz);
        if (here != center) {
            center = here;
            if (truncated) {
                // Too many blocks to show them all: keep showing the nearest ones.
                int gen = generation.get();
                worker.execute(() -> queueRebuild(gen));
            }
        }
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

    /** A block changed in the client world (main thread): rescan its chunk if a wanted block is involved. */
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
        mesh = BlockMesh.EMPTY;
        worker.execute(() -> {
            if (gen == generation.get()) {
                hits.clear();
                mesh = BlockMesh.EMPTY;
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

    /** Copies the sections that may hold wanted blocks and hands them to the scan thread. */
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
        int cx = ChunkPos.getPackedX(key);
        int cz = ChunkPos.getPackedZ(key);
        worker.execute(() -> {
            if (gen != generation.get()) {
                return;
            }
            List<SectionHits> found = scan(copies, f, cx, cz);
            List<SectionHits> old = found == null ? hits.remove(key) : hits.put(key, found);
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
    private static List<SectionHits> scan(List<SectionCopy> copies, Filter f, int cx, int cz) {
        List<SectionHits> out = new ArrayList<>(copies.size());
        for (SectionCopy c : copies) {
            IntArrayList found = new IntArrayList();
            for (int i = 0; i < 4096; i++) {
                int kind = f.kind(c.states().get(i & 15, i >> 8, i >> 4 & 15));
                if (kind >= 0) {
                    found.add(kind << 12 | i);
                }
            }
            if (!found.isEmpty()) {
                out.add(new SectionHits(cx, c.sectionY(), cz, found.toIntArray()));
            }
        }
        return out.isEmpty() ? null : out;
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
            Long2IntLinkedOpenHashMap all = nearest();
            BlockMesh built = BlockMesh.build(all, rules);
            if (gen == generation.get()) {
                mesh = built;
            }
        });
    }

    /** Scan thread: every found block, section by section from the player outwards, up to the cap. */
    private Long2IntLinkedOpenHashMap nearest() {
        long c = center;
        int px = ChunkSectionPos.unpackX(c);
        int py = ChunkSectionPos.unpackY(c);
        int pz = ChunkSectionPos.unpackZ(c);
        List<SectionHits> sections = new ArrayList<>();
        hits.values().forEach(sections::addAll);
        sections.sort(Comparator.comparingInt(h -> (h.x() - px) * (h.x() - px) + (h.y() - py) * (h.y() - py) + (h.z() - pz) * (h.z() - pz)));
        Long2IntLinkedOpenHashMap all = new Long2IntLinkedOpenHashMap();
        all.defaultReturnValue(-1);
        for (SectionHits h : sections) {
            for (int p : h.packed()) {
                if (all.size() >= MAX_BLOCKS) {
                    truncated = true;
                    return all;
                }
                all.put(BlockPos.asLong((h.x() << 4) + (p & 15), (h.y() << 4) + (p >> 8 & 15), (h.z() << 4) + (p >> 4 & 15)), p >>> 12);
            }
        }
        truncated = false;
        return all;
    }
}
