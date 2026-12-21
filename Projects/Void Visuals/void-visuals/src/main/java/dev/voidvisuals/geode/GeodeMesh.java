package dev.voidvisuals.geode;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.bytes.ByteArrayList;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.util.math.BlockPos;

/**
 * Ready-to-draw geometry for the found geode blocks, built on the scan thread and swapped in whole.
 * Full blocks are merged into one shape: outlines keep only the edges where the shape bends (no grid
 * lines across flat walls) and faces between two found blocks are dropped. Buds and clusters are not
 * full blocks, so each gets its own smaller box. Coordinates are floats relative to an origin, so
 * they stay precise far from 0,0.
 */
public final class GeodeMesh {
    public static final GeodeMesh EMPTY = new GeodeMesh(0, 0, 0, new float[0], new byte[0], new float[0], new byte[0], 0);

    /** Inset of the bud and cluster boxes inside their block. */
    private static final float CRYSTAL_INSET = 0.22f;

    public final double originX;
    public final double originY;
    public final double originZ;
    /** Line segments: 6 floats each (two corners). */
    public final float[] lines;
    public final byte[] lineKinds;
    /** Quads: 12 floats each (four corners). */
    public final float[] quads;
    public final byte[] quadKinds;
    /** Number of highlighted blocks. */
    public final int blocks;

    private GeodeMesh(double ox, double oy, double oz, float[] lines, byte[] lineKinds, float[] quads, byte[] quadKinds, int blocks) {
        this.originX = ox;
        this.originY = oy;
        this.originZ = oz;
        this.lines = lines;
        this.lineKinds = lineKinds;
        this.quads = quads;
        this.quadKinds = quadKinds;
        this.blocks = blocks;
    }

    public boolean isEmpty() {
        return blocks == 0;
    }

    /** Builds the mesh for these blocks (position → kind). Runs on the scan thread. */
    static GeodeMesh build(Long2ByteOpenHashMap found) {
        if (found.isEmpty()) {
            return EMPTY;
        }
        long first = found.keySet().iterator().nextLong();
        int ox = BlockPos.unpackLongX(first);
        int oy = BlockPos.unpackLongY(first);
        int oz = BlockPos.unpackLongZ(first);
        Builder b = new Builder(ox, oy, oz);
        found.long2ByteEntrySet().fastForEach(e -> {
            long key = e.getLongKey();
            byte kind = e.getByteValue();
            int x = BlockPos.unpackLongX(key);
            int y = BlockPos.unpackLongY(key);
            int z = BlockPos.unpackLongZ(key);
            if (kind == GeodeScanner.CRYSTAL) {
                b.crystal(x, y, z, kind);
            } else {
                b.block(found, key, x, y, z, kind);
            }
        });
        return new GeodeMesh(ox, oy, oz, b.lines.toFloatArray(), b.lineKinds.toByteArray(),
                b.quads.toFloatArray(), b.quadKinds.toByteArray(), found.size());
    }

    private static final class Builder {
        final int ox;
        final int oy;
        final int oz;
        final FloatArrayList lines = new FloatArrayList();
        final ByteArrayList lineKinds = new ByteArrayList();
        final FloatArrayList quads = new FloatArrayList();
        final ByteArrayList quadKinds = new ByteArrayList();
        private final LongArrayList around = new LongArrayList(4);

        Builder(int ox, int oy, int oz) {
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
        }

        /** A full block: faces that touch no other full found block, and the edges where the shape bends. */
        void block(Long2ByteOpenHashMap found, long key, int x, int y, int z, byte kind) {
            float fx = x - ox;
            float fy = y - oy;
            float fz = z - oz;
            if (!solid(found, x - 1, y, z)) quad(kind, fx, fy, fz, fx, fy + 1, fz, fx, fy + 1, fz + 1, fx, fy, fz + 1);
            if (!solid(found, x + 1, y, z)) quad(kind, fx + 1, fy, fz, fx + 1, fy, fz + 1, fx + 1, fy + 1, fz + 1, fx + 1, fy + 1, fz);
            if (!solid(found, x, y - 1, z)) quad(kind, fx, fy, fz, fx, fy, fz + 1, fx + 1, fy, fz + 1, fx + 1, fy, fz);
            if (!solid(found, x, y + 1, z)) quad(kind, fx, fy + 1, fz, fx + 1, fy + 1, fz, fx + 1, fy + 1, fz + 1, fx, fy + 1, fz + 1);
            if (!solid(found, x, y, z - 1)) quad(kind, fx, fy, fz, fx + 1, fy, fz, fx + 1, fy + 1, fz, fx, fy + 1, fz);
            if (!solid(found, x, y, z + 1)) quad(kind, fx, fy, fz + 1, fx, fy + 1, fz + 1, fx + 1, fy + 1, fz + 1, fx + 1, fy, fz + 1);
            // Twelve edges: along each axis, at the four corners (u, v) of the cross-section.
            for (int u = 0; u <= 1; u++) {
                for (int v = 0; v <= 1; v++) {
                    // Along X: the edge is shared with the cells offset in Y and Z.
                    if (crease(found, key, x, y + u - 1, z + v - 1, 0, 1, 0, 0, 0, 1)) {
                        line(kind, fx, fy + u, fz + v, fx + 1, fy + u, fz + v);
                    }
                    if (crease(found, key, x + u - 1, y, z + v - 1, 1, 0, 0, 0, 0, 1)) {
                        line(kind, fx + u, fy, fz + v, fx + u, fy + 1, fz + v);
                    }
                    if (crease(found, key, x + u - 1, y + v - 1, z, 1, 0, 0, 0, 1, 0)) {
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
        private boolean crease(Long2ByteOpenHashMap found, long self, int x, int y, int z,
                               int ax, int ay, int az, int bx, int by, int bz) {
            around.clear();
            boolean c00 = add(found, x, y, z);
            boolean c10 = add(found, x + ax, y + ay, z + az);
            boolean c01 = add(found, x + bx, y + by, z + bz);
            boolean c11 = add(found, x + ax + bx, y + ay + by, z + az + bz);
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

        private boolean add(Long2ByteOpenHashMap found, int x, int y, int z) {
            long k = BlockPos.asLong(x, y, z);
            byte kind = found.getOrDefault(k, (byte) -1);
            if (kind >= 0 && kind != GeodeScanner.CRYSTAL) {
                around.add(k);
                return true;
            }
            return false;
        }

        private static boolean solid(Long2ByteOpenHashMap found, int x, int y, int z) {
            byte kind = found.getOrDefault(BlockPos.asLong(x, y, z), (byte) -1);
            return kind >= 0 && kind != GeodeScanner.CRYSTAL;
        }

        /** A bud or cluster: a smaller box of its own. */
        void crystal(int x, int y, int z, byte kind) {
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

        private void line(byte kind, float x0, float y0, float z0, float x1, float y1, float z1) {
            lines.add(x0);
            lines.add(y0);
            lines.add(z0);
            lines.add(x1);
            lines.add(y1);
            lines.add(z1);
            lineKinds.add(kind);
        }

        private void quad(byte kind, float... corners) {
            quads.addElements(quads.size(), corners);
            quadKinds.add(kind);
        }
    }
}
