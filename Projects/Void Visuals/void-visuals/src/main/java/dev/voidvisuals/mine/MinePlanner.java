package dev.voidvisuals.mine;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.Predicate;

/**
 * Plans a way to a block by walking and digging (A*). Every place on the way has a floor, so it goes down in
 * steps and never digs straight down. Runs a slice per tick, so a long search doesn't freeze the game.
 */
public final class MinePlanner {
    /** Places looked at before giving up. */
    private static final int LIMIT = 40_000;
    private static final int MAX_DROP = 3;
    private static final double WALK = 4.6;
    private static final double JUMP = 7;
    private static final double NEVER = Double.POSITIVE_INFINITY;

    private static final class Node {
        final BlockPos pos;
        Node from;
        double cost = NEVER;
        double total;
        boolean done;

        Node(BlockPos pos) {
            this.pos = pos;
        }
    }

    /** Extra cost of a step, on top of walking and digging; infinite forbids it. */
    public interface Rule {
        double cost(BlockPos from, BlockPos to);
    }

    private record Entry(Node node, double total) {
    }

    private final ClientWorld world;
    private final PlayerEntity player;
    private final BlockPos destination;
    private final Predicate<BlockPos> arrived;
    private final double guess;
    private final Rule rule;
    private final Map<BlockState, Double> digTimes = new HashMap<>();
    private final Long2ObjectOpenHashMap<Node> nodes = new Long2ObjectOpenHashMap<>();
    private final PriorityQueue<Entry> open = new PriorityQueue<>((a, b) -> Double.compare(a.total(), b.total()));
    private int visited;
    private List<BlockPos> path;
    private boolean finished;

    public MinePlanner(ClientWorld world, PlayerEntity player, BlockPos start, BlockPos destination, Predicate<BlockPos> arrived) {
        this(world, player, start, destination, arrived, (from, to) -> 0);
    }

    public MinePlanner(ClientWorld world, PlayerEntity player, BlockPos start, BlockPos destination, Predicate<BlockPos> arrived, Rule rule) {
        this.rule = rule;
        this.world = world;
        this.player = player;
        this.destination = destination;
        this.arrived = arrived;
        // Most of the way is stone. Guessing that much keeps the search aimed at the block.
        this.guess = WALK + Math.min(40, 1.6 * Digging.ticks(player, Blocks.STONE.getDefaultState(), 1.5f));
        reach(start, null, 0);
    }

    /** Places from which a block can be mined: beside it at foot or head height, under it, or in its place. */
    public static Predicate<BlockPos> besides(BlockPos block) {
        return p -> {
            int side = Math.abs(p.getX() - block.getX()) + Math.abs(p.getZ() - block.getZ());
            int up = block.getY() - p.getY();
            return side == 1 && (up == 0 || up == 1) || side == 0 && (up == 0 || up == 2);
        };
    }

    /** Searches on. Returns whether it is finished; {@link #path()} is then the way, or null if there is none. */
    public boolean step(int budget) {
        while (!finished && budget-- > 0) {
            Entry entry = open.poll();
            if (entry == null || ++visited > LIMIT) {
                finished = true;
            } else if (!entry.node().done) {
                entry.node().done = true;
                if (arrived.test(entry.node().pos)) {
                    finish(entry.node());
                } else {
                    expand(entry.node());
                }
            }
        }
        return finished;
    }

    /** From the start to the last place, both included. */
    public List<BlockPos> path() {
        return path;
    }

    private void finish(Node end) {
        path = new ArrayList<>();
        for (Node n = end; n != null; n = n.from) {
            path.add(n.pos);
        }
        Collections.reverse(path);
        finished = true;
    }

    private void expand(Node node) {
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos next = node.pos.offset(side);
            if (!world.getChunkManager().isChunkLoaded(next.getX() >> 4, next.getZ() >> 4)) {
                continue;
            }
            tryMove(node, next, WALK);
            tryMove(node, next.up(), JUMP);
            tryMove(node, next.down(), WALK + 1);
            // Longer drops only where the way down is already open.
            for (int drop = 2; drop <= MAX_DROP && Digging.isOpen(world, next.down(drop - 1)) && Digging.isOpen(world, next.down(drop)); drop++) {
                tryMove(node, next.down(drop), WALK + 2 * drop);
            }
        }
    }

    private void tryMove(Node from, BlockPos to, double cost) {
        if (!isSafe(world, to)) {
            return;
        }
        for (BlockPos cell : cells(from.pos, to)) {
            cost += digTime(cell);
            if (cost == NEVER) {
                return;
            }
        }
        reach(to, from, from.cost + cost + rule.cost(from.pos, to));
    }

    private void reach(BlockPos pos, Node from, double cost) {
        Node node = nodes.computeIfAbsent(pos.asLong(), k -> new Node(pos));
        // Also turns away steps that cost forever.
        if (node.done || cost >= node.cost) {
            return;
        }
        node.cost = cost;
        node.from = from;
        node.total = cost + guess * pos.getManhattanDistance(destination);
        open.add(new Entry(node, node.total));
    }

    /** Whether a player can stand here once it is dug out. */
    public static boolean isSafe(ClientWorld world, BlockPos pos) {
        return Digging.isFloor(world, pos.down()) && !Digging.isBesideLava(world, pos) && !Digging.isBesideLava(world, pos.up())
                && !Digging.isBesideLava(world, pos.down());
    }

    /** The cells that must be open for a step, in the order to dig them: from the top, so the rest is in view. */
    public static List<BlockPos> cells(BlockPos from, BlockPos to) {
        if (to.getY() > from.getY()) {
            return List.of(from.up(2), to.up(), to);
        }
        BlockPos beside = new BlockPos(to.getX(), from.getY(), to.getZ());
        return to.getY() == from.getY() ? List.of(beside.up(), beside)
                : List.of(beside.up(), beside, beside.down());
    }

    private double digTime(BlockPos pos) {
        if (Digging.isOpen(world, pos)) {
            return 0;
        }
        if (!Digging.canDig(world, pos)) {
            return NEVER;
        }
        BlockState state = world.getBlockState(pos);
        return digTimes.computeIfAbsent(state, s -> Digging.ticks(player, s, s.getHardness(world, pos)));
    }
}
