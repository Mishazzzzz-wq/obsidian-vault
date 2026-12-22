package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.util.Aim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.attribute.EnvironmentAttributes;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * Gets Attack Aura out of cobwebs with a water bucket. The water goes on the floor a few blocks away from the opponent
 * and flows into the web, so it's hard to block with a web of their own, and is picked up again afterwards.
 */
final class AuraWater {
    /** How far the water may have to flow. Every block takes a quarter of a second. */
    private static final int FLOW = 3;
    /** Ticks the water gets to arrive before trying another place, and to be picked up again. */
    private static final int ARRIVE = 35;
    private static final int PICK_UP = 30;

    /** Where the water is meant to go, and where it was put. */
    private BlockPos planned;
    private BlockPos placed;
    private int age;
    /** The last try didn't work, so pour it straight onto the web. */
    private boolean direct;

    void tickTimer() {
        age++;
    }

    void stop() {
        planned = null;
        placed = null;
        direct = false;
    }

    /** Its own water, which Drain must leave alone. */
    BlockPos placed() {
        return placed;
    }

    /** Pours water while stuck in a web. Null when free, waiting for the water, or without a bucket. */
    PlayerInput escape(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, AuraItems items) {
        List<BlockPos> webs = AuraPlace.websAround(self);
        int bucket = AttackAura.slot(self, s -> s.isOf(Items.WATER_BUCKET));
        if (webs.isEmpty()) {
            planned = null;
            direct = false;
            return null;
        }
        World world = self.getEntityWorld();
        if (placed != null || bucket < 0
                || world.getEnvironmentAttributes().getAttributeValue(EnvironmentAttributes.WATER_EVAPORATES_GAMEPLAY, self.getEntityPos())) {
            return null;
        }
        items.release(client);
        BlockPos eyes = BlockPos.ofFloored(self.getEyePos());
        BlockPos goal;
        if (webs.contains(eyes)) {
            // From inside a web, every click lands on that web's side behind you: look at the opponent to pour behind you.
            Direction facing = Direction.fromHorizontalDegrees(AttackAura.yawTo(self, target));
            boolean behind = !direct && isFree(world, eyes.offset(facing.getOpposite()));
            goal = behind ? eyes.offset(facing.getOpposite()) : eyes.up();
            AttackAura.turn(self, behind ? facing.getPositiveHorizontalDegrees() : self.getYaw(), behind ? 0 : 90);
        } else {
            if (planned == null || AuraPlace.find(self, target, planned) == null) {
                planned = direct ? null : choose(self, target, webs);
            }
            goal = planned;
            Vec3d point = goal == null ? null : AuraPlace.find(self, target, goal);
            if (point == null) {
                // No room on the floor: onto the web itself.
                goal = webs.getFirst().up();
                point = Vec3d.ofCenter(webs.getFirst()).add(0, 0.5, 0);
            }
            Aim.at(self, point);
        }
        AttackAura.select(self, bucket);
        if (AuraPlace.fills(AuraPlace.lookAhead(self, RaycastContext.FluidHandling.NONE), goal)) {
            client.interactionManager.interactItem(self, Hand.MAIN_HAND);
            self.swingHand(Hand.MAIN_HAND);
            placed = goal.toImmutable();
            planned = null;
            age = 0;
        }
        return AuraItems.STAND;
    }

    /** Takes the water back once free, or when it didn't reach the web. */
    PlayerInput pickUp(MinecraftClient client, ClientPlayerEntity self, AuraItems items) {
        if (placed == null) {
            return null;
        }
        boolean stuck = AuraPlace.inWeb(self);
        if (stuck && age < ARRIVE) {
            return null;
        }
        direct = stuck;
        if (!stuck && age < ARRIVE) {
            // Free early: the time for picking up starts now.
            age = ARRIVE;
        }
        World world = self.getEntityWorld();
        int bucket = AttackAura.slot(self, s -> s.isOf(Items.BUCKET));
        Vec3d middle = Vec3d.ofCenter(placed);
        double reach = self.getBlockInteractionRange();
        if (age > ARRIVE + PICK_UP || bucket < 0 || !isSource(world, placed) || self.getEyePos().squaredDistanceTo(middle) > reach * reach) {
            // Give the server's answer to the placed water a moment before believing it isn't there.
            placed = age > 5 ? null : placed;
            return null;
        }
        items.release(client);
        AttackAura.select(self, bucket);
        Aim.at(self, middle);
        BlockHitResult hit = AuraPlace.lookAhead(self, RaycastContext.FluidHandling.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(placed)) {
            client.interactionManager.interactItem(self, Hand.MAIN_HAND);
            self.swingHand(Hand.MAIN_HAND);
            placed = null;
        }
        return AuraItems.STAND;
    }

    /** A random floor spot the water reaches the web from: out of the opponent's reach if there is one, else the far side. */
    private static BlockPos choose(ClientPlayerEntity self, PlayerEntity target, List<BlockPos> webs) {
        World world = self.getEntityWorld();
        double reach = self.getBlockInteractionRange();
        double own = target.getEyePos().distanceTo(self.getEntityPos());
        List<BlockPos> best = new ArrayList<>();
        int bestScore = 0;
        for (Map.Entry<BlockPos, Integer> spot : flowInto(world, webs).entrySet()) {
            BlockPos pos = spot.getKey();
            double fromTarget = target.getEyePos().distanceTo(Vec3d.ofBottomCenter(pos));
            int score = 1 + (fromTarget > own ? 2 : 0) + (fromTarget > reach ? 4 : 0) + (spot.getValue() > 1 ? 1 : 0);
            if (score < bestScore || AuraPlace.find(self, target, pos) == null) {
                continue;
            }
            if (score > bestScore) {
                best.clear();
                bestScore = score;
            }
            best.add(pos);
        }
        return best.isEmpty() ? null : best.get(self.getRandom().nextInt(best.size()));
    }

    /** Free floor spots around the lowest webs, with how many blocks water put there has to flow. */
    private static Map<BlockPos, Integer> flowInto(World world, List<BlockPos> webs) {
        int floor = webs.stream().mapToInt(BlockPos::getY).min().orElseThrow();
        Map<BlockPos, Integer> steps = new HashMap<>();
        Queue<BlockPos> open = new ArrayDeque<>();
        for (BlockPos web : webs) {
            if (web.getY() == floor) {
                steps.put(web, 0);
                open.add(web);
            }
        }
        while (!open.isEmpty()) {
            BlockPos pos = open.remove();
            int next = steps.get(pos) + 1;
            for (Direction side : Direction.Type.HORIZONTAL) {
                BlockPos beside = pos.offset(side);
                // Without a floor the water would fall instead of flowing on.
                if (next <= FLOW && !steps.containsKey(beside) && isFree(world, beside) && world.getBlockState(beside.down()).blocksMovement()) {
                    steps.put(beside, next);
                    open.add(beside);
                }
            }
        }
        steps.keySet().removeAll(webs);
        return steps;
    }

    private static boolean isFree(World world, BlockPos pos) {
        return world.getBlockState(pos).isReplaceable() && world.getFluidState(pos).isEmpty();
    }

    private static boolean isSource(World world, BlockPos pos) {
        return world.getFluidState(pos).isIn(FluidTags.WATER) && world.getFluidState(pos).isStill();
    }
}
