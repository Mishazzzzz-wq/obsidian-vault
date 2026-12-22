package dev.voidvisuals.scan;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.util.math.BlockPos;

/**
 * Ready-to-draw geometry for the found blocks, built on the scan thread and swapped in whole.
 * Full blocks are merged into one shape: outlines keep only the edges where the shape bends (no grid
 * lines across flat walls) and faces between two joined blocks are dropped. Kinds marked small (geode
 * buds and clusters) each get a smaller box of their own. Coordinates are floats relative to an origin, so
 * they stay precise far from 0,0.
 */
public final class BlockMesh {
    public static final BlockMesh EMPTY = new BlockMesh(0, 0, 0, new float[0], new int[0], new float[0], new int[0], 0, new float[0], new int[0]);

    /** How a module wants its blocks drawn. */
    public interface Rules {
        /** Whether this kind is drawn as a smaller box that joins nothing. */
        default boolean small(int kind) {
            return false;
        }

        /** Whether touching blocks of these two (not small) kinds become one shape. */
        boolean joins(int a, int b);

        /** Whether to work out the connected groups, for tracers. */
        default boolean groups() {
            return false;
        }
    }

    /** At most this many groups are kept, nearest first. */
    private static final int MAX_GROUPS = 500;

    /** Inset of the bud and cluster boxes inside their block. */
    private static final float CRYSTAL_INSET = 0.22f;

    public final double originX;
    public final double originY;
    public final double originZ;
    /** Line segments: 6 floats each (two corners). */
    public final float[] lines;
    public final int[] lineKinds;
    /** Quads: 12 floats each (four corners). */
    public final float[] quads;
    public final int[] quadKinds;
    /** Number of highlighted blocks. */
    public final int blocks;
    /** Middle of each group of connected blocks, 3 floats each. */
    public final float[] groups;
    public final int[] groupKinds;

    private BlockMesh(double ox, double oy, double oz, float[] lines, int[] lineKinds, float[] quads, int[] quadKinds, int blocks,
                      float[] groups, int[] groupKinds) {
        this.originX = ox;
        this.originY = oy;
        this.originZ = oz;
        this.lines = lines;
        this.lineKinds = lineKinds;
        this.quads = quads;
        this.quadKinds = quadKinds;
        this.blocks = blocks;
        this.groups = groups;
        this.groupKinds = groupKinds;
    }

    public boolean isEmpty() {
        return blocks == 0;
    }

    /** Builds the mesh for these blocks (position → kind, nearest first). Runs on the scan thread. */
    static BlockMesh build(Long2IntLinkedOpenHashMap found, Rules rules) {
        if (found.isEmpty()) {
            return EMPTY;
        }
        long first = found.firstLongKey();
        int ox = BlockPos.unpackLongX(first);
        int oy = BlockPos.unpackLongY(first);
        int oz = BlockPos.unpackLongZ(first);
        Builder b = new Builder(ox, oy, oz, rules);
        found.long2IntEntrySet().fastForEach(e -> {
            long key = e.getLongKey();
            int kind = e.getIntValue();
            int x = BlockPos.unpackLongX(key);
            int y = BlockPos.unpackLongY(key);
            int z = BlockPos.unpackLongZ(key);
            if (rules.small(kind)) {
                b.crystal(x, y, z, kind);
            } else {
                b.block(found, key, x, y, z, kind);
            }
        });
        if (rules.groups()) {
            b.findGroups(found);
        }
        return new BlockMesh(ox, oy, oz, b.lines.toFloatArray(), b.lineKinds.toIntArray(),
                b.quads.toFloatArray(), b.quadKinds.toIntArray(), found.size(),
                b.groups.toFloatArray(), b.groupKinds.toIntArray());
    }

    private static final class Builder {
        final int ox;
        final int oy;
        final int oz;
        final FloatArrayList lines = new FloatArrayList();
        final IntArrayList lineKinds = new IntArrayList();
        final FloatArrayList quads = new FloatArrayList();
        final IntArrayList quadKinds = new IntArrayList();
        final FloatArrayList groups = new FloatArrayList();
        final IntArrayList groupKinds = new IntArrayList();
        private final Rules rules;
        private final LongArrayList around = new LongArrayList(4);

        Builder(int ox, int oy, int oz, Rules rules) {
            this.rules = rules;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
        }

        /** A full block: faces that touch no other full found block, and the edges where the shape bends. */
        void block(Long2IntLinkedOpenHashMap found, long key, int x, int y, int z, int kind) {
            float fx = x - ox;
            float fy = y - oy;
            float fz = z - oz;
            if (!solid(found, kind, x - 1, y, z)) quad(kind, fx, fy, fz, fx, fy + 1, fz, fx, fy + 1, fz + 1, fx, fy, fz + 1);
            if (!solid(found, kind, x + 1, y, z)) quad(kind, fx + 1, fy, fz, fx + 1, fy, fz + 1, fx + 1, fy + 1, fz + 1, fx + 1, fy + 1, fz);
            if (!solid(found, kind, x, y - 1, z)) quad(kind, fx, fy, fz, fx, fy, fz + 1, fx + 1, fy, fz + 1, fx + 1, fy, fz);
            if (!solid(found, kind, x, y + 1, z)) quad(kind, fx, fy + 1, fz, fx + 1, fy + 1, fz, fx + 1, fy + 1, fz + 1, fx, fy + 1, fz + 1);
            if (!solid(found, kind, x, y, z - 1)) quad(kind, fx, fy, fz, fx + 1, fy, fz, fx + 1, fy + 1, fz, fx, fy + 1, fz);
            if (!solid(found, kind, x, y, z + 1)) quad(kind, fx, fy, fz + 1, fx, fy + 1, fz + 1, fx + 1, fy + 1, fz + 1, fx + 1, fy, fz + 1);
            // Twelve edges: along each axis, at the four corners (u, v) of the cross-section.
            for (int u = 0; u <= 1; u++) {
                for (int v = 0; v <= 1; v++) {
                    // Along X: the edge is shared with the cells offset in Y and Z.
                    if (crease(found, kind, key, x, y + u - 1, z + v - 1, 0, 1, 0, 0, 0, 1)) {
                        line(kind, fx, fy + u, fz + v, fx + 1, fy + u, fz + v);
                    }
                    if (crease(found, kind, key, x + u - 1, y, z + v - 1, 1, 0, 0, 0, 0, 1)) {
                        line(kind, fx + u, fy, fz + v, fx + u, fy + 1, fz + v);
                    }
                    if (crease(found, kind, key, x + u - 1, y + v - 1, z, 1, 0, 0, 0, 1, 0)) {
                        line(kind, fx + u, fy + v, fz, fx + u, fy + v, fz + 1);
                    }
                }
            }
        }

        /**
         * Whether the edge shared by the four cells (x, y, z) + {0, a} + {0, b} is a visible bend of
         * the merged shape, drawn once: by the occupied cell with the smallest key. One or three
         * occupied cells make a corner; two make one only when they touch diagonally.
         */
        private boolean crease(Long2IntLinkedOpenHashMap found, int kind, long self, int x, int y, int z,
                               int ax, int ay, int az, int bx, int by, int bz) {
            around.clear();
            boolean c00 = add(found, kind, x, y, z);
            boolean c10 = add(found, kind, x + ax, y + ay, z + az);
            boolean c01 = add(found, kind, x + bx, y + by, z + bz);
            boolean c11 = add(found, kind, x + ax + bx, y + ay + by, z + az + bz);
            int count = around.size();
            boolean bend = count == 1 || count == 3 || (count == 2 && c00 == c11 && c10 == c01);
            if (!bend) {
                return false;
            }
            long min = Long.MAX_VALUE;
            for (int i = 0; i < count; i++) {
                min = Math.min(min, around.getLong(i));
            }
            return min == self;
        }

        private boolean add(Long2IntLinkedOpenHashMap found, int kind, int x, int y, int z) {
            if (solid(found, kind, x, y, z)) {
                around.add(BlockPos.asLong(x, y, z));
                return true;
            }
            return false;
        }

        /** Whether the block here is part of the same shape as a block of this kind. */
        private boolean solid(Long2IntLinkedOpenHashMap found, int kind, int x, int y, int z) {
            int other = found.get(BlockPos.asLong(x, y, z));
            return other >= 0 && !rules.small(other) && rules.joins(kind, other);
        }

        /** Flood fill over blocks of one kind that touch, corners included. */
        void findGroups(Long2IntLinkedOpenHashMap found) {
            LongOpenHashSet seen = new LongOpenHashSet(found.size());
            LongArrayList open = new LongArrayList();
            var it = found.long2IntEntrySet().fastIterator();
            while (it.hasNext() && groupKinds.size() < MAX_GROUPS) {
                var start = it.next();
                int kind = start.getIntValue();
                if (!seen.add(start.getLongKey())) {
                    continue;
                }
                open.add(start.getLongKey());
                double sx = 0;
                double sy = 0;
                double sz = 0;
                int n = 0;
                while (!open.isEmpty()) {
                    long at = open.popLong();
                    int x = BlockPos.unpackLongX(at);
                    int y = BlockPos.unpackLongY(at);
                    int z = BlockPos.unpackLongZ(at);
                    sx += x - ox;
                    sy += y - oy;
                    sz += z - oz;
                    n++;
                    for (int i = 0; i < 27; i++) {
                        long next = BlockPos.asLong(x + i % 3 - 1, y + i / 3 % 3 - 1, z + i / 9 - 1);
                        if (found.get(next) == kind && seen.add(next)) {
                            open.add(next);
                        }
                    }
                }
                groups.add((float) (sx / n + 0.5));
                groups.add((float) (sy / n + 0.5));
                groups.add((float) (sz / n + 0.5));
                groupKinds.add(kind);
            }
        }

        /** A bud or cluster: a smaller box of its own. */
        void crystal(int x, int y, int z, int kind) {
            float x0 = x - ox + CRYSTAL_INSET;
            float y0 = y - oy + CRYSTAL_INSET;
            float z0 = z - oz + CRYSTAL_INSET;
            float x1 = x - ox + 1 - CRYSTAL_INSET;
            float y1 = y - oy + 1 - CRYSTAL_INSET;
            float z1 = z - oz + 1 - CRYSTAL_INSET;
            quad(kind, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1);
            quad(kind, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
            quad(kind, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
            quad(kind, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
            quad(kind, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
            quad(kind, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1);
            line(kind, x0, y0, z0, x1, y0, z0);
            line(kind, x0, y1, z0, x1, y1, z0);
            line(kind, x0, y0, z1, x1, y0, z1);
            line(kind, x0, y1, z1, x1, y1, z1);
            line(kind, x0, y0, z0, x0, y1, z0);
            line(kind, x1, y0, z0, x1, y1, z0);
            line(kind, x0, y0, z1, x0, y1, z1);
            line(kind, x1, y0, z1, x1, y1, z1);
            line(kind, x0, y0, z0, x0, y0, z1);
            line(kind, x1, y0, z0, x1, y0, z1);
            line(kind, x0, y1, z0, x0, y1, z1);
            line(kind, x1, y1, z0, x1, y1, z1);
        }

        private void line(int kind, float x0, float y0, float z0, float x1, float y1, float z1) {
            lines.add(x0);
            lines.add(y0);
            lines.add(z0);
            lines.add(x1);
            lines.add(y1);
            lines.add(z1);
            lineKinds.add(kind);
        }

        private void quad(int kind, float... corners) {
            quads.addElements(quads.size(), corners);
            quadKinds.add(kind);
        }
    }
}
