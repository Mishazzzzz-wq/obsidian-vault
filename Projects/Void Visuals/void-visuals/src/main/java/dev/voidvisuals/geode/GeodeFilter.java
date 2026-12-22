package dev.voidvisuals.geode;

import dev.voidvisuals.scan.BlockMesh;
import dev.voidvisuals.scan.BlockScanner;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;

/** Which blocks belong to a geode, from the Geode Finder's settings. */
public record GeodeFilter(boolean calcite, boolean basalt) implements BlockScanner.Filter {
    public static final int BUDDING = 0;
    public static final int AMETHYST = 1;
    public static final int CRYSTAL = 2;
    public static final int CALCITE = 3;
    public static final int BASALT = 4;

    /** The whole geode is one shape; buds and clusters are small boxes inside it. */
    public static final BlockMesh.Rules RULES = new BlockMesh.Rules() {
        @Override
        public boolean small(int kind) {
            return kind == CRYSTAL;
        }

        @Override
        public boolean joins(int a, int b) {
            return true;
        }
    };

    @Override
    public int kind(BlockState state) {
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
