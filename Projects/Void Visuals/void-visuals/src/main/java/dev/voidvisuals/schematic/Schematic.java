package dev.voidvisuals.schematic;

import net.minecraft.block.BlockState;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/**
 * The blocks of a schematic without its air, counted from its lowest corner. {@code corner} is where that corner is seen
 * from the schematic's own origin, which Litematica places it by.
 */
public record Schematic(String name, int sizeX, int sizeY, int sizeZ, BlockPos corner, List<Cell> cells) {
    public record Cell(int x, int y, int z, BlockState state) {
    }

    static Schematic of(String name, List<Cell> cells) {
        int x0 = Integer.MAX_VALUE;
        int y0 = Integer.MAX_VALUE;
        int z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        int y1 = Integer.MIN_VALUE;
        int z1 = Integer.MIN_VALUE;
        for (Cell c : cells) {
            x0 = Math.min(x0, c.x);
            y0 = Math.min(y0, c.y);
            z0 = Math.min(z0, c.z);
            x1 = Math.max(x1, c.x);
            y1 = Math.max(y1, c.y);
            z1 = Math.max(z1, c.z);
        }
        BlockPos corner = new BlockPos(x0, y0, z0);
        return new Schematic(name, x1 - x0 + 1, y1 - y0 + 1, z1 - z0 + 1, corner, cells.stream()
                .map(c -> new Cell(c.x - corner.getX(), c.y - corner.getY(), c.z - corner.getZ(), c.state)).toList());
    }

    /** Mirrored and then turned around its origin, in the order Litematica does it. */
    public Schematic changed(BlockMirror mirror, BlockRotation rotation) {
        return of(name, cells.stream().map(c -> {
            int x = c.x + corner.getX();
            int z = c.z + corner.getZ();
            x = mirror == BlockMirror.FRONT_BACK ? -x : x;
            z = mirror == BlockMirror.LEFT_RIGHT ? -z : z;
            BlockPos at = new BlockPos(x, c.y + corner.getY(), z).rotate(rotation);
            return new Cell(at.getX(), at.getY(), at.getZ(), c.state.mirror(mirror).rotate(rotation));
        }).toList());
    }

    /** Turned clockwise by a quarter, seen from above. */
    public Schematic turned() {
        return changed(BlockMirror.NONE, BlockRotation.CLOCKWISE_90);
    }
}
