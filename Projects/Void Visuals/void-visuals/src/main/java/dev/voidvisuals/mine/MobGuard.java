package dev.voidvisuals.mine;

import dev.voidvisuals.util.Aim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.RangedAttackMob;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.Angerable;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.mob.RavagerEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;

/** Defends Auto Miner against mobs: hits what comes close, walks up to archers and backs away from creepers. */
public final class MobGuard {
    private static final double CREEPER_RANGE = 8;
    private static final double RANGED_RANGE = 14;
    private static final double MELEE_RANGE = 6;
    /** Creepers light their fuse at 3 blocks and it goes out again at 7. */
    private static final double CREEPER_KEEP_AWAY = 4;
    private static final double CREEPER_LIT_KEEP_AWAY = 7.5;
    private static final double DANGER_RANGE = 20;
    /** Ticks without landing a hit before a mob is left alone, and for how long: it may be behind bars or a gap. */
    private static final int PATIENCE = 120;
    private static final int IGNORE = 200;

    private final Map<Integer, Integer> ignoredUntil = new HashMap<>();
    private MobEntity enemy;
    private int waiting;

    public void reset() {
        ignoredUntil.clear();
        enemy = null;
        waiting = 0;
    }

    /** One tick of fighting. Returns the movement, or null when no mob is a threat right now. */
    public PlayerInput tick(MinecraftClient client, ClientPlayerEntity self) {
        MobEntity next = nearestThreat(self);
        if (next != enemy) {
            enemy = next;
            waiting = 0;
        }
        if (enemy == null) {
            return null;
        }
        if (++waiting > PATIENCE) {
            ignoredUntil.put(enemy.getId(), self.age + IGNORE);
        }
        selectWeapon(self);
        Vec3d aim = new Vec3d(enemy.getX(), enemy.getBodyY(0.6), enemy.getZ());
        boolean facing = Aim.at(self, aim);
        if (self.getAttackCooldownProgress(0.5f) >= 1f && client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == enemy) {
            client.interactionManager.attackEntity(self, enemy);
            self.swingHand(Hand.MAIN_HAND);
            waiting = 0;
        }
        double distance = self.distanceTo(enemy);
        boolean back = false;
        boolean forward = false;
        if (enemy instanceof CreeperEntity creeper) {
            boolean lit = creeper.getFuseSpeed() > 0 || creeper.isIgnited();
            // With the weapon ready, let it walk into reach; back off between hits and from a lit fuse.
            boolean ready = self.getAttackCooldownProgress(0.5f) >= 1f;
            back = (lit ? distance < CREEPER_LIT_KEEP_AWAY : !ready && distance < CREEPER_KEEP_AWAY) && canStep(self, -1);
        } else if (enemy instanceof RangedAttackMob && enemy.isOnGround()) {
            forward = facing && distance > 2.5 && canStep(self, 1);
        }
        boolean jump = (back || forward) && self.horizontalCollision && self.isOnGround();
        return new PlayerInput(forward, back, false, false, jump, false, false);
    }

    /** Whether a mob is close enough to fight. */
    public boolean isThreatened(ClientPlayerEntity self) {
        return nearestThreat(self) != null;
    }

    /** A mob that a miner can't fight and should leave alone, or null. */
    public static MobEntity danger(ClientPlayerEntity self) {
        for (Entity e : MinecraftClient.getInstance().world.getEntities()) {
            if ((e instanceof WardenEntity || e instanceof WitherEntity || e instanceof EnderDragonEntity
                    || e instanceof RavagerEntity || e instanceof ElderGuardianEntity)
                    && e.isAlive() && self.distanceTo(e) < DANGER_RANGE) {
                return (MobEntity) e;
            }
        }
        return null;
    }

    /** Whether the last damage came from a mob, seen or not. */
    public static boolean hurtByMob(ClientPlayerEntity self) {
        DamageSource source = self.getRecentDamageSource();
        return source != null && source.getAttacker() instanceof MobEntity;
    }

    private MobEntity nearestThreat(ClientPlayerEntity self) {
        MobEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity e : MinecraftClient.getInstance().world.getEntities()) {
            if (!(e instanceof MobEntity mob) || !mob.isAlive() || !isHostile(mob) || !self.canSee(mob)
                    || ignoredUntil.getOrDefault(mob.getId(), 0) > self.age) {
                continue;
            }
            double distance = self.distanceTo(mob);
            double range = mob instanceof CreeperEntity ? CREEPER_RANGE : mob instanceof RangedAttackMob ? RANGED_RANGE : MELEE_RANGE;
            // A creeper this close comes before anything nearer.
            double order = mob instanceof CreeperEntity ? distance - CREEPER_RANGE : distance;
            if (distance < range && order < bestDistance) {
                best = mob;
                bestDistance = order;
            }
        }
        return best;
    }

    /** Monsters, but neutral mobs (endermen, zombified piglins, wolves, bees) only once they're angry. */
    private static boolean isHostile(MobEntity mob) {
        if (mob instanceof EndermanEntity enderman) {
            return enderman.isAngry();
        }
        return mob instanceof Angerable ? mob.isAttacking() : mob instanceof Monster;
    }

    private static void selectWeapon(ClientPlayerEntity self) {
        int axe = -1;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = self.getInventory().getStack(i);
            if (stack.isIn(ItemTags.SWORDS)) {
                self.getInventory().setSelectedSlot(i);
                return;
            }
            if (axe < 0 && stack.isIn(ItemTags.AXES)) {
                axe = i;
            }
        }
        if (axe >= 0) {
            self.getInventory().setSelectedSlot(axe);
        }
    }

    /** Whether the next block forward (1) or back (-1) is safe: open, or one step up or down. */
    private static boolean canStep(ClientPlayerEntity self, int direction) {
        BlockPos next = BlockPos.ofFloored(self.getEntityPos().add(0, 0.2, 0).add(Vec3d.fromPolar(0, self.getYaw()).multiply(direction)));
        var world = MinecraftClient.getInstance().world;
        for (int up = 1; up >= -1; up--) {
            BlockPos pos = next.up(up);
            if (Digging.isOpen(world, pos) && Digging.isOpen(world, pos.up()) && MinePlanner.isSafe(world, pos)) {
                return true;
            }
        }
        return false;
    }
}
