package dev.voidvisuals.module.impl.pvp;

import net.minecraft.block.AbstractPressurePlateBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FallingBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EmptyBlockView;
import net.minecraft.world.World;

import java.util.function.Predicate;

/**
 * Catches Attack Aura's opponent in cobwebs. Beside a wall it builds a trap instead: a web at the head, a pressure plate
 * at the feet, which water can't get into, and blocks around them, open only towards you.
 */
final class AuraWebs {
    private static final double REACH = 4.3;
    /** Ticks between two webs, and how long after breaking a shield a web still counts as part of it. */
    private static final int WAIT = 60;
    private static final int STUN = 15;
    private static final int AFTER_HIT = 8;
    /** Ticks one trap may take, and the break after it. */
    private static final int BUILD_TIME = 80;
    private static final int BUILD_BREAK = 100;
    /** Ticks after a click before the next, so the server can answer. */
    private static final int CLICK_WAIT = 2;
    /** Ticks a running opponent is led by, and the distance from which to keep running after them. */
    private static final int LEAD = 3;
    private static final double KEEP_UP = 2.6;
    private static final Predicate<ItemStack> WEB = s -> s.isOf(Items.COBWEB);
    private static final Predicate<ItemStack> PLATE = s -> s.getItem() instanceof BlockItem b && b.getBlock() instanceof AbstractPressurePlateBlock;

    private final AttackAura aura;
    private int webWait;
    private int stun;
    private int sinceHit = AFTER_HIT;
    private int building;
    private int clickWait;

    AuraWebs(AttackAura aura) {
        this.aura = aura;
    }

    void tickTimers() {
        webWait--;
        stun--;
        sinceHit++;
        clickWait--;
        if (building < 0) {
            building++;
        }
    }

    void stop() {
        building = 0;
        stun = 0;
    }

    /** A broken shield is the best moment for a web: they can't block for five seconds. */
    void hit(boolean shieldBroken) {
        sinceHit = 0;
        if (shieldBroken) {
            stun = STUN;
        }
    }

    PlayerInput tick(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, double distance, AuraItems items) {
        if (distance > REACH || AttackAura.slot(self, WEB) < 0) {
            return null;
        }
        if (aura.trap() && building >= 0 && besideWall(target)) {
            PlayerInput input = build(client, self, target, items);
            if (input != null) {
                return input;
            }
        }
        return web(client, self, target, distance, items);
    }

    /** One web at the feet: after breaking a shield, right after a hit, or when they run. */
    private PlayerInput web(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, double distance, AuraItems items) {
        Vec3d moved = new Vec3d(target.getX() - target.lastX, 0, target.getZ() - target.lastZ);
        boolean fleeing = distance > 2.5 && moved.dotProduct(target.getEntityPos().subtract(self.getEntityPos()).normalize()) > 0.1;
        // With their shield up, the web waits for it to break. Someone knocked into the air would fly past it.
        boolean due = webWait <= 0 && target.isOnGround() && (fleeing || sinceHit < AFTER_HIT) && !Shieldbreaker.shieldBlocks(target, self);
        if (AuraPlace.inWeb(target) || !(stun > 0 || due)) {
            return null;
        }
        // Where they'll be once the web is there, or else right where they are.
        for (int ahead = LEAD; ahead >= 0; ahead -= LEAD) {
            BlockPos cell = BlockPos.ofFloored(target.getEntityPos().add(moved.multiply(ahead)).add(0, 0.1, 0));
            if (place(client, self, target, cell, WEB, items)) {
                return approach(self, distance);
            }
        }
        return null;
    }

    /** Keeps up with someone running while the web is aimed. */
    private PlayerInput approach(ClientPlayerEntity self, double distance) {
        return distance > KEEP_UP && aura.groundAhead(self, 1) ? new PlayerInput(true, false, false, false, false, false, true) : AuraItems.STAND;
    }

    private PlayerInput build(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, AuraItems items) {
        World world = self.getEntityWorld();
        BlockPos feet = BlockPos.ofFloored(target.getEntityPos().add(0, 0.1, 0));
        BlockPos head = feet.up();
        boolean placing = place(client, self, target, head, WEB, items)
                || place(client, self, target, feet, PLATE, items);
        // The box is only worth building around someone who is held.
        if (!placing && world.getBlockState(head).isOf(Blocks.COBWEB)) {
            Direction open = Direction.getFacing(self.getX() - target.getX(), 0, self.getZ() - target.getZ());
            for (BlockPos level : new BlockPos[]{feet, head}) {
                for (Direction side : Direction.Type.HORIZONTAL) {
                    placing = placing || (side != open && place(client, self, target, level.offset(side), AuraWebs::isWall, items));
                }
            }
            placing = placing || place(client, self, target, head.up(), AuraWebs::isWall, items);
        }
        if (!placing) {
            return null;
        }
        if (++building > BUILD_TIME) {
            building = -BUILD_BREAK;
        }
        return AuraItems.STAND;
    }

    /** Works on putting an item into a free place. Returns false when it's taken, out of sight, or there's no such item. */
    private boolean place(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, BlockPos cell, Predicate<ItemStack> item, AuraItems items) {
        World world = self.getEntityWorld();
        int slot = AttackAura.slot(self, item);
        boolean solid = slot >= 0 && isWall(self.getInventory().getStack(slot));
        BlockState state = world.getBlockState(cell);
        Box box = new Box(cell);
        if (slot < 0 || !state.isReplaceable() || !world.getFluidState(cell).isEmpty() || self.getBoundingBox().intersects(box)
                || (solid && target.getBoundingBox().intersects(box))) {
            return false;
        }
        Vec3d point = AuraPlace.find(self, target, cell);
        if (point == null) {
            return false;
        }
        items.release(client);
        AttackAura.select(self, slot);
        if (clickWait <= 0 && AuraPlace.click(client, self, cell, point)) {
            clickWait = CLICK_WAIT;
            if (item == WEB) {
                webWait = WAIT;
                stun = 0;
            }
        }
        return true;
    }

    /** A solid wall, feet to head, right beside them. */
    private static boolean besideWall(PlayerEntity target) {
        World world = target.getEntityWorld();
        BlockPos feet = BlockPos.ofFloored(target.getEntityPos().add(0, 0.1, 0));
        for (Direction side : Direction.Type.HORIZONTAL) {
            BlockPos wall = feet.offset(side);
            if (world.getBlockState(wall).isFullCube(world, wall) && world.getBlockState(wall.up()).isFullCube(world, wall.up())) {
                return true;
            }
        }
        return false;
    }

    /** Whole, solid blocks without a use of their own. */
    private static boolean isWall(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item)) {
            return false;
        }
        Block block = item.getBlock();
        BlockState state = block.getDefaultState();
        return state.isFullCube(EmptyBlockView.INSTANCE, BlockPos.ORIGIN) && !state.hasBlockEntity() && !(block instanceof FallingBlock)
                && block != Blocks.TNT && block != Blocks.CRAFTING_TABLE;
    }
}
