package dev.voidvisuals.ai;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/** The kinds of blocks the {@link BaseAi} counts. They come from blocks.json, which the training data was counted with too. */
public final class BlockKinds {
    /** Names, where * stands for anything at the start or the end. */
    private record Groups(Map<String, List<String>> kinds, List<String> made, List<String> notMade) {
    }

    /** For each block that counts, one bit per kind. */
    private static final Map<Block, Integer> BITS = new IdentityHashMap<>();
    private static final Map<Block, Boolean> MADE = new IdentityHashMap<>();
    private static final List<String> NAMES;

    static {
        Groups groups = BaseAi.load("blocks.json", Groups.class);
        NAMES = List.copyOf(groups.kinds.keySet());
        for (Block block : Registries.BLOCK) {
            String name = Registries.BLOCK.getId(block).getPath();
            int bits = 0;
            for (int i = 0; i < NAMES.size(); i++) {
                bits |= matches(name, groups.kinds.get(NAMES.get(i))) ? 1 << i : 0;
            }
            if (bits != 0) {
                BITS.put(block, bits);
            }
            if (matches(name, groups.made) && !matches(name, groups.notMade)) {
                MADE.put(block, true);
            }
        }
    }

    private BlockKinds() {
    }

    private static boolean matches(String name, List<String> patterns) {
        for (String pattern : patterns) {
            if (pattern.startsWith("*") ? name.endsWith(pattern.substring(1))
                    : pattern.endsWith("*") ? name.startsWith(pattern.substring(0, pattern.length() - 1)) : name.equals(pattern)) {
                return true;
            }
        }
        return false;
    }

    public static List<String> names() {
        return NAMES;
    }

    public static boolean counts(BlockState state) {
        return BITS.containsKey(state.getBlock());
    }

    /** Calls back with the number of each kind the block belongs to. */
    public static void each(BlockState state, IntConsumer kind) {
        for (int bits = BITS.getOrDefault(state.getBlock(), 0); bits != 0; bits &= bits - 1) {
            kind.accept(Integer.numberOfTrailingZeros(bits));
        }
    }

    /** Whether players crafted the block to build walls and floors with. */
    public static boolean isMade(BlockState state) {
        return MADE.containsKey(state.getBlock());
    }
}
