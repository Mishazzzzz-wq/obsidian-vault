package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.ai.BaseAi;
import dev.voidvisuals.ai.BlockKinds;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.ItemEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

/**
 * Looks for grief damage around the middle of a base: crafted walls with ragged edges and holes, fire, spilled lava
 * and water, and items lying around. tools/base-ai/grief.py measures its examples the same way.
 */
final class GriefCheck {
    private static final int AROUND = 24;
    private static final int SIZE = AROUND * 2 + 1;
    /** With fewer crafted blocks, such as a stash dug into stone, there are no walls to judge. */
    private static final int MIN_MADE = 40;

    private GriefCheck() {
    }

    /** How sure the AI is that the place was griefed, in percent. */
    static int griefed(ClientWorld world, BaseDetector.Place place) {
        BlockPos corner = place.middle().add(-AROUND, -AROUND, -AROUND);
        boolean[] made = new boolean[SIZE * SIZE * SIZE];
        boolean[] open = new boolean[made.length];
        int total = 0;
        int fire = 0;
        int lava = 0;
        int water = 0;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        for (int i = 0; i < made.length; i++) {
            BlockState state = world.getBlockState(pos.set(corner, i % SIZE, i / SIZE / SIZE, i / SIZE % SIZE));
            open[i] = state.isAir() || state.isReplaceable();
            if (BlockKinds.isMade(state)) {
                made[i] = true;
                total++;
            } else if (state.getBlock() instanceof AbstractFireBlock) {
                fire++;
            } else if (!state.getFluidState().isEmpty() && !state.getFluidState().isStill()) {
                lava += state.getFluidState().isIn(FluidTags.LAVA) ? 1 : 0;
                water += state.getFluidState().isIn(FluidTags.WATER) ? 1 : 0;
            }
        }
        if (total < MIN_MADE) {
            return 0;
        }
        int loose = 0;
        int edge = 0;
        int holes = 0;
        for (int i = 0; i < made.length; i++) {
            if (!made[i] && !open[i]) {
                continue;
            }
            int near = 0;
            for (Direction side : Direction.values()) {
                int x = i % SIZE + side.getOffsetX();
                int y = i / SIZE / SIZE + side.getOffsetY();
                int z = i / SIZE % SIZE + side.getOffsetZ();
                near += x >= 0 && y >= 0 && z >= 0 && x < SIZE && y < SIZE && z < SIZE && made[(y * SIZE + z) * SIZE + x] ? 1 : 0;
            }
            if (made[i]) {
                loose += near <= 1 ? 1 : 0;
                edge += near == 2 ? 1 : 0;
            } else if (near >= 4) {
                holes++;
            }
        }
        int items = world.getEntitiesByClass(ItemEntity.class, Box.from(corner.toCenterPos()).stretch(SIZE, SIZE, SIZE), item -> true).size();
        double share = 1000.0 / total;
        return (int) (BaseAi.griefed(total, loose * share, edge * share, holes * share, fire, lava, water, items, place.things().size()) * 100);
    }
}
