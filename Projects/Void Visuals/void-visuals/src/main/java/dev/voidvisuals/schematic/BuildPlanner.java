package dev.voidvisuals.schematic;

import dev.voidvisuals.mine.Digging;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

/**
 * Finds the nearest place to stand for a job, and the way there (Dijkstra). It walks, climbs single steps, drops at most
 * three blocks, and can stack blocks under itself and dig them away again. It never digs anything else.
 */
public final class BuildPlanner {
    public static final int MAX_DROP = 3;
    private static final double LONELY = 24;
    private static final int LIMIT = 30_000;
    private static final int MARGIN = 10;
    private static final double PILLAR = 14;

    private static final class Node {
        final BlockPos pos;
        Node from;
        double cost = Double.MAX_VALUE;
        int stacked;
        boolean done;

        Node(BlockPos pos) {
            this.pos = pos;
        }
    }

    /** {@code end} marks a place that will do, once nothing cheaper is left. */
    private record Entry(Node node, double cost, boolean end) {
    }

    private final ClientWorld world;
    private final Blueprint plan;
    private final Predicate<BlockPos> scaffold;
    private final int blocks;
    private final ToIntFunction<BlockPos> goal;
    private final ToDoubleFunction<BlockPos> dislike;
    private final BlockPos low;
    private final BlockPos high;
    private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
    private final PriorityQueue<Entry> open = new PriorityQueue<>((a, b) -> Double.compare(a.cost, b.cost));
    private int visited;
    private List<BlockPos> path;
    private boolean finished;

    /**
     * @param scaffold blocks this put there and may dig away
     * @param blocks   how many it may stack
     * @param goal     how many jobs can be done from a place; 0 if it won't do
     * @param dislike  extra cost of a place that works but isn't good
     */
    public BuildPlanner(ClientWorld world, Blueprint plan, BlockPos start, Predicate<BlockPos> scaffold, int blocks,
                        ToIntFunction<BlockPos> goal, ToDoubleFunction<BlockPos> dislike) {
        this.world = world;
        this.plan = plan;
        this.scaffold = scaffold;
        this.blocks = blocks;
        this.goal = goal;
        this.dislike = dislike;
        this.low = new BlockPos(Math.min(plan.min.getX(), start.getX()) - MARGIN, Math.min(plan.min.getY(), start.getY()) - MARGIN,
                Math.min(plan.min.getZ(), start.getZ()) - MARGIN);
        this.high = new BlockPos(Math.max(plan.max.getX(), start.getX()) + MARGIN, Math.max(plan.max.getY(), start.getY()) + 3,
                Math.max(plan.max.getZ(), start.getZ()) + MARGIN);
        reach(start, null, 0, 0);
    }

    /** Searches for a while. Returns whether it is finished; {@link #path()} is then the way, or null. */
    public boolean step(long nanos) {
        long until = System.nanoTime() + nanos;
        while (!finished && System.nanoTime() < until) {
            Entry entry = open.poll();
            if (entry == null || visited > LIMIT) {
                finished = true;
            } else if (entry.end) {
                path = new ArrayList<>();
                for (Node n = entry.node; n != null; n = n.from) {
                    path.add(n.pos);
                }
                Collections.reverse(path);
                finished = true;
            } else if (!entry.node.done) {
                entry.node.done = true;
                visited++;
                int jobs = goal.applyAsInt(entry.node.pos);
                if (jobs > 0) {
                    // Rather a few steps further, where one stop is enough for many blocks.
                    open.add(new Entry(entry.node, entry.cost + LONELY / jobs + dislike.applyAsDouble(entry.node.pos), true));
                }
                expand(entry.node);
            }
        }
        return finished;
    }

    public List<BlockPos> path() {
        return path;
    }

    private void expand(Node node) {
        BlockPos p = node.pos;
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos next = p.offset(side);
            if (!world.getChunkManager().isChunkLoaded(next.getX() >> 4, next.getZ() >> 4)) {
                continue;
            }
            if (canStand(world, next.up()) && isOpen(world, p.up(2))) {
                reach(next.up(), node, 2, 0);
            }
            if (!isOpen(world, next.up()) || !isFootRoom(world, next)) {
                continue;
            }
            for (int drop = 0; drop <= MAX_DROP; drop++) {
                BlockPos to = next.down(drop);
                if (!isFootRoom(world, to)) {
                    break;
                }
                if (canStand(world, to)) {
                    reach(to, node, 1 + drop, 0);
                    break;
                }
            }
        }
        if (node.stacked < blocks && canStack(p)) {
            reach(p.up(), node, PILLAR, 1);
        }
        if (scaffold.test(p.down()) && Digging.isFloor(world, p.down(2))) {
            reach(p.down(), node, 4, 0);
        }
    }

    /** Room to jump and put a block below, where the schematic has none. */
    private boolean canStack(BlockPos p) {
        BlockState here = world.getBlockState(p);
        return plan.at(p) == null && here.isReplaceable() && here.getFluidState().isEmpty() && isOpen(world, p.up()) && isOpen(world, p.up(2));
    }

    private void reach(BlockPos pos, Node from, double step, int stacked) {
        if (pos.getX() < low.getX() || pos.getY() < low.getY() || pos.getZ() < low.getZ()
                || pos.getX() > high.getX() || pos.getY() > high.getY() || pos.getZ() > high.getZ()) {
            return;
        }
        Node node = nodes.computeIfAbsent(pos.asLong(), k -> new Node(pos));
        double cost = (from == null ? 0 : from.cost) + step;
        if (node.done || cost >= node.cost) {
            return;
        }
        node.cost = cost;
        node.from = from;
        node.stacked = (from == null ? 0 : from.stacked) + stacked;
        open.add(new Entry(node, cost, false));
    }

    static boolean isOpen(ClientWorld world, BlockPos pos) {
        return Digging.isOpen(world, pos);
    }

    /** Open, or with something as low as a carpet in it. */
    static boolean isFootRoom(ClientWorld world, BlockPos pos) {
        if (Digging.isOpen(world, pos)) {
            return true;
        }
        BlockState state = world.getBlockState(pos);
        var shape = state.getCollisionShape(world, pos);
        return state.getFluidState().isEmpty() && !shape.isEmpty() && shape.getBoundingBox().maxY <= 0.2;
    }

    /** Whether it is safe to stand somewhere. */
    static boolean canStand(ClientWorld world, BlockPos pos) {
        return Digging.isFloor(world, pos.down()) && isFootRoom(world, pos) && isOpen(world, pos.up())
                && !world.getFluidState(pos.down()).isIn(FluidTags.LAVA) && !Digging.isBesideLava(world, pos);
    }

    /** Whether a fall that hurts is next to a place. */
    static boolean isEdge(ClientWorld world, BlockPos pos) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                boolean floor = false;
                for (int down = 0; down <= MAX_DROP + 1 && !floor; down++) {
                    floor = !world.getBlockState(pos.add(x, -down, z)).getCollisionShape(world, pos.add(x, -down, z)).isEmpty();
                }
                if (!floor) {
                    return true;
                }
            }
        }
        return false;
    }
}
