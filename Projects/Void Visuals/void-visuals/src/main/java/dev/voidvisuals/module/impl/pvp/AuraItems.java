package dev.voidvisuals.module.impl.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.function.Predicate;

/**
 * What Attack Aura does with items other than weapons in its SMP and UHC gamemodes: golden apples, totems,
 * the shield, ender pearls and the bow. Items are held with the use key, so they take their normal time.
 */
final class AuraItems {
    static final PlayerInput STAND = new PlayerInput(false, false, false, false, false, false, false);
    private static final double PEARL_DISTANCE = 10;
    /** With Aggro on, pearls are thrown from closer. */
    private static final double AGGRO_PEARL_DISTANCE = 7;
    /** With Drain on, a mending opponent gets even less room. */
    private static final double DRAIN_PEARL_DISTANCE = 5;
    /** An opponent with this much health left is worth finishing instead of healing first. */
    static final float WEAK = 6;
    /** Ticks to eat an apple. */
    private static final int EAT_TIME = 32;
    private static final double BOW_DISTANCE = 8;
    /** Ticks between two pearls, and between two offhand swaps (the server has to answer the first). */
    private static final int PEARL_WAIT = 60;
    private static final int SWAP_WAIT = 10;
    /** Ticks the shield stays up after a shot, while the arrow is on its way. */
    private static final int ARROW_FLIGHT = 15;
    /** Ticks for a fully drawn bow. */
    private static final int FULL_DRAW = 20;

    private final AttackAura aura;
    private final AuraCare care;
    private final AuraDrain drain = new AuraDrain();
    private final AuraWater water = new AuraWater();
    private final AuraWebs webs;
    private final AuraBag bag;
    private boolean holding;
    private boolean consuming;
    private float lastHealth;
    /** Health lost per tick lately. */
    private float losing;
    private int pearlWait;
    private int swapWait;
    private int arrowWait;

    AuraItems(AttackAura aura) {
        this.aura = aura;
        this.webs = new AuraWebs(aura);
        this.bag = new AuraBag(aura);
        this.care = new AuraCare(aura, this, bag);
    }

    /** Uses an item if the situation calls for one. Returns the movement for this tick, or null to keep fighting. */
    PlayerInput tick(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, double distance, boolean visible) {
        tickTimers(self);
        double nearest = Math.min(distance, aura.nearestOpponent(self));
        PlayerInput input = keepConsuming(self, target, distance);
        // Water needs a moment to arrive, so it's poured before healing.
        if (input == null && aura.waterOut()) {
            input = water.escape(client, self, target, this);
        }
        if (input == null) {
            input = heal(client, self, target);
        }
        if (input == null) {
            input = fillOffhand(client, self);
        }
        if (input == null) {
            input = block(client, self, target, distance);
        }
        if (input == null) {
            input = water.pickUp(client, self, this);
        }
        if (input == null && aura.drain()) {
            input = drain.webWater(client, self, target, water.placed(), this);
        }
        if (input == null && aura.webbing() && visible && !AuraPlace.inWeb(self)) {
            input = webs.tick(client, self, target, distance, this);
        }
        boolean interrupt = aura.drain() && AuraDrain.isMending(target);
        if (input == null && !interrupt) {
            input = care.mend(client, self, nearest);
        }
        care.wearArmor(client, self);
        if (input == null && !interrupt && !pressing(self, target)) {
            input = care.buffs(client, self, distance);
            if (input == null) {
                input = care.food(client, self, distance);
            }
        }
        if (input == null && visible) {
            input = aura.isUhc() ? shoot(client, self, target, distance) : pearl(client, self, target, distance);
        }
        if (input == null) {
            release(client);
        }
        return input;
    }

    /** With nobody to fight: heal, eat, mend and get dressed. Returns null when there's nothing to do. */
    PlayerInput idle(MinecraftClient client, ClientPlayerEntity self) {
        tickTimers(self);
        double nearest = aura.nearestOpponent(self);
        PlayerInput input = keepConsuming(self, null, nearest);
        if (input == null) {
            input = water.pickUp(client, self, this);
        }
        if (input == null) {
            input = fillOffhand(client, self);
        }
        if (input == null) {
            input = care.food(client, self, nearest);
        }
        if (input == null) {
            input = care.mend(client, self, nearest);
        }
        care.wearArmor(client, self);
        if (input == null) {
            release(client);
        }
        return input;
    }

    void stop(MinecraftClient client) {
        release(client);
        care.stop();
        water.stop();
        webs.stop();
        losing = 0;
        lastHealth = 0;
    }

    /** The opponent was just hit, and maybe lost their shield to it. */
    void hit(boolean shieldBroken) {
        webs.hit(shieldBroken);
    }

    private void tickTimers(ClientPlayerEntity self) {
        water.tickTimer();
        webs.tickTimers();
        bag.tick(MinecraftClient.getInstance(), self);
        pearlWait--;
        swapWait--;
        arrowWait--;
        care.tickTimers();
        drain.tickTimer();
        float health = self.getHealth() + self.getAbsorptionAmount();
        losing += (Math.max(0, lastHealth - health) - losing) / EAT_TIME;
        lastHealth = health;
    }

    /** Aggro: the opponent is nearly dead or busy eating, and you're healthy enough to go for it. */
    private boolean pressing(ClientPlayerEntity self, PlayerEntity target) {
        return aura.aggro() && self.getHealth() + self.getAbsorptionAmount() > WEAK
                && (target.getHealth() + target.getAbsorptionAmount() <= WEAK
                || (target.isUsingItem() && target.getActiveItem().contains(DataComponentTypes.FOOD)));
    }

    /** Starts eating or drinking what's in a hotbar slot. */
    void consume(MinecraftClient client, ClientPlayerEntity self, int slot) {
        release(client);
        hold(client, self, slot, Hand.MAIN_HAND);
        consuming = true;
    }

    /** Finishes what is being eaten, unless it's ordinary food and someone gets close. */
    private PlayerInput keepConsuming(ClientPlayerEntity self, PlayerEntity target, double distance) {
        if (!consuming || !self.isUsingItem() || (distance < AttackAura.SPRINT_DISTANCE && !isApple(self.getActiveItem())
                && self.getHungerManager().getFoodLevel() > 6)) {
            consuming = false;
            return null;
        }
        if (target == null) {
            return STAND;
        }
        AttackAura.aimAt(self, target);
        return new PlayerInput(false, aura.groundAhead(self, -1), false, false, false, false, false);
    }

    /** Lets go of the use key. A drawn bow fires, everything else just stops. */
    void release(MinecraftClient client) {
        if (!holding) {
            return;
        }
        holding = false;
        consuming = false;
        arrowWait = 0;
        client.options.useKey.setPressed(false);
        if (client.player != null && client.interactionManager != null && client.player.isUsingItem()) {
            client.interactionManager.stopUsingItem(client.player);
        }
    }

    /** Heals at the chosen health, or earlier if the damage taken lately would kill before an apple is eaten. */
    private PlayerInput heal(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target) {
        float health = self.getHealth() + self.getAbsorptionAmount();
        if ((health > aura.eatBelow() && health - losing * EAT_TIME > 2) || pressing(self, target)) {
            return null;
        }
        PlayerInput input = self.getHealth() < self.getMaxHealth() - 4 ? care.healingPotion(client, self) : null;
        int apple = AttackAura.slot(self, AuraItems::isApple);
        if (input != null || apple < 0 || care.potionOnTheWay()) {
            return input;
        }
        consume(client, self, apple);
        return keepConsuming(self, target, 0);
    }

    private static boolean isApple(ItemStack stack) {
        return stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
    }

    /** Keeps a totem (SMP) or shield (Diamond SMP, UHC) in the offhand, whichever the hotbar has. */
    private PlayerInput fillOffhand(MinecraftClient client, ClientPlayerEntity self) {
        if (swapWait > 0 || !self.getOffHandStack().isEmpty()) {
            return null;
        }
        Predicate<ItemStack> totem = s -> s.isOf(Items.TOTEM_OF_UNDYING);
        Predicate<ItemStack> shield = s -> s.isOf(Items.SHIELD);
        int slot = AttackAura.slot(self, aura.prefersTotem() ? totem : shield);
        if (slot < 0) {
            slot = AttackAura.slot(self, aura.prefersTotem() ? shield : totem);
        }
        if (slot < 0) {
            return null;
        }
        release(client);
        if (self.getInventory().getSelectedSlot() != slot) {
            // The server hears about the slot during the next tick; the swap follows then.
            AttackAura.select(self, slot);
        } else {
            self.networkHandler.sendPacket(new PlayerActionC2SPacket(
                    PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ORIGIN, Direction.DOWN));
            swapWait = SWAP_WAIT;
        }
        return STAND;
    }

    /** Raises the shield against a drawn bow, a loaded crossbow or a mace coming down. */
    private PlayerInput block(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, double distance) {
        ItemStack held = target.getMainHandStack();
        boolean shot = distance > AttackAura.SPRINT_DISTANCE
                && ((held.getItem() instanceof BowItem && target.isUsingItem()) || CrossbowItem.isCharged(held));
        boolean smash = held.isOf(Items.MACE) && target.getY() - self.getY() > 1.5
                && (MaceItem.shouldDealAdditionalDamage(target) || target.getY() < target.lastY);
        if (shot) {
            arrowWait = ARROW_FLIGHT;
        }
        shot |= arrowWait > 0 && distance > AttackAura.SPRINT_DISTANCE;
        ItemStack shield = self.getOffHandStack();
        if (!(shot || smash) || !shield.isOf(Items.SHIELD) || self.getItemCooldownManager().isCoolingDown(shield)) {
            return null;
        }
        if (!(holding && self.getActiveItem().isOf(Items.SHIELD))) {
            release(client);
            hold(client, self, aura.weapon(self), Hand.OFF_HAND);
        }
        AttackAura.aimAt(self, target);
        return new PlayerInput(shot && aura.groundAhead(self, 1), false, false, false, false, false, false);
    }

    private double pearlDistance(PlayerEntity target) {
        if (aura.drain() && AuraDrain.isMending(target)) {
            return DRAIN_PEARL_DISTANCE;
        }
        return aura.aggro() ? AGGRO_PEARL_DISTANCE : PEARL_DISTANCE;
    }

    private PlayerInput pearl(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, double distance) {
        int pearl = AttackAura.slot(self, s -> s.isOf(Items.ENDER_PEARL));
        // A pearl costs 5 health on landing.
        if (pearl < 0 || pearlWait > 0 || distance < pearlDistance(target) || !target.isOnGround()
                || self.getHealth() <= aura.eatBelow() + 5
                || self.getItemCooldownManager().isCoolingDown(self.getInventory().getStack(pearl))) {
            return null;
        }
        float pitch = launchPitch(distance, target.getY() - self.getEyeY(), 1.5, 0.03, true);
        if (Float.isNaN(pitch)) {
            return null;
        }
        release(client);
        AttackAura.select(self, pearl);
        if (AttackAura.turn(self, AttackAura.yawTo(self, target), pitch)) {
            client.interactionManager.interactItem(self, Hand.MAIN_HAND);
            self.swingHand(Hand.MAIN_HAND);
            pearlWait = PEARL_WAIT;
        }
        return STAND;
    }

    private PlayerInput shoot(MinecraftClient client, ClientPlayerEntity self, PlayerEntity target, double distance) {
        int bow = AttackAura.slot(self, s -> s.getItem() instanceof BowItem);
        if (bow < 0 || distance < BOW_DISTANCE || self.getProjectileType(self.getInventory().getStack(bow)).isEmpty()) {
            if (holding && self.getActiveItem().getItem() instanceof BowItem) {
                // Too close now: changing the slot puts the bow away without wasting the arrow.
                AttackAura.select(self, aura.weapon(self));
                self.clearActiveItem();
            }
            return null;
        }
        // Where the target will be when the arrow gets there.
        double flight = distance / 2.8;
        double dx = target.getX() + (target.getX() - target.lastX) * flight - self.getX();
        double dz = target.getZ() + (target.getZ() - target.lastZ) * flight - self.getZ();
        float pitch = launchPitch(Math.hypot(dx, dz), target.getBodyY(0.6) - self.getEyeY() + 0.1, 3, 0.05, false);
        if (Float.isNaN(pitch)) {
            return null;
        }
        boolean aimed = AttackAura.turn(self, (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch);
        if (!(holding && self.getActiveItem().getItem() instanceof BowItem)) {
            release(client);
            hold(client, self, bow, Hand.MAIN_HAND);
        } else if (aimed && self.getItemUseTime() >= FULL_DRAW) {
            release(client);
        }
        return STAND;
    }

    private void hold(MinecraftClient client, ClientPlayerEntity self, int slot, Hand hand) {
        AttackAura.select(self, slot);
        client.interactionManager.interactItem(self, hand);
        client.options.useKey.setPressed(true);
        holding = true;
    }

    /**
     * The flattest pitch whose flight passes {@code height} above the eyes at {@code distance}, or NaN if out of
     * reach. Thrown items slow down before they move each tick, arrows after.
     */
    static float launchPitch(double distance, double height, double speed, double gravity, boolean thrown) {
        for (float up = -60; up <= 45; up += 0.25f) {
            double vx = speed * Math.cos(Math.toRadians(up));
            double vy = speed * Math.sin(Math.toRadians(up));
            double x = 0;
            double y = 0;
            for (int t = 0; t < 100 && x < distance; t++) {
                if (thrown) {
                    vy = (vy - gravity) * 0.99;
                    vx *= 0.99;
                }
                double step = Math.min(1, (distance - x) / vx);
                x += vx * step;
                y += vy * step;
                if (!thrown) {
                    vy = vy * 0.99 - gravity;
                    vx *= 0.99;
                }
            }
            if (x >= distance - 1e-6 && y >= height) {
                return -up;
            }
        }
        return Float.NaN;
    }
}
