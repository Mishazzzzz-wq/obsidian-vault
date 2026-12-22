package dev.voidvisuals.mine;

import dev.voidvisuals.util.Aim;
import dev.voidvisuals.util.ItemWear;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;

import java.util.function.Predicate;

/**
 * Keeps a working pickaxe at hand. A worn one with Mending is held while bottles o' enchanting are thrown from the
 * offhand, so it gets the XP. What was in the offhand comes back afterwards.
 */
public final class PickaxeCare {
    public enum Result {
        READY,
        /** Mending or fetching a pickaxe: don't do anything else. */
        BUSY,
        /** No usable pickaxe, and no way to repair one. */
        NONE
    }

    private static final int HOTBAR = 9;
    private static final float REPAIRED = 0.95f;
    /** Ticks between two bottles, so the XP arrives before the next is thrown. */
    private static final int THROW_WAIT = 8;
    /** Ticks for the server to answer an inventory click. */
    private static final int CLICK_WAIT = 5;
    /** Bottles in a row without any repair before giving up on mending. */
    private static final int WASTED = 12;

    private boolean mending;
    private int wait;
    private int thrown;
    private int lastDamage;
    private boolean useless;
    /** Where the bottles came from and what the offhand held before, or -1. */
    private int bottlesFrom = -1;
    private ItemStack displaced = ItemStack.EMPTY;

    public void reset() {
        mending = false;
        useless = false;
        bottlesFrom = -1;
        displaced = ItemStack.EMPTY;
        wait = 0;
    }

    /** Whether the offhand holds bottles now, or is about to. */
    public boolean usesOffhand() {
        return mending || bottlesFrom >= 0;
    }

    /** @param below the share of durability under which it mends, or 0 to never mend */
    public Result tick(MinecraftClient client, ClientPlayerEntity self, float below) {
        if (--wait > 0) {
            return Result.BUSY;
        }
        if (!mending && bottlesFrom >= 0) {
            giveBack(client, self);
            return Result.BUSY;
        }
        int pickaxe = find(self, 0, HOTBAR, s -> s.isIn(ItemTags.PICKAXES));
        int usable = Digging.toolFor(self, Blocks.STONE.getDefaultState());
        if (usable >= 0) {
            pickaxe = usable;
        }
        if (pickaxe >= 0 && below > 0 && !useless && wantsMending(self, self.getInventory().getStack(pickaxe), below)) {
            mend(client, self, pickaxe);
            return Result.BUSY;
        }
        if (mending) {
            mending = false;
            return Result.BUSY;
        }
        if (usable >= 0) {
            return Result.READY;
        }
        int spare = find(self, HOTBAR, PlayerInventory.MAIN_SIZE, s -> s.isIn(ItemTags.PICKAXES) && !Digging.isWornOut(s));
        if (spare < 0) {
            return Result.NONE;
        }
        click(client, self, spare, pickaxe >= 0 ? pickaxe : self.getInventory().getSelectedSlot());
        return Result.BUSY;
    }

    /** Puts the offhand back at once, for when the module is turned off halfway. */
    public void stop(MinecraftClient client, ClientPlayerEntity self) {
        if (bottlesFrom >= 0) {
            giveBack(client, self);
        }
        reset();
    }

    private boolean wantsMending(ClientPlayerEntity self, ItemStack pickaxe, float below) {
        return ItemWear.takesXp(pickaxe) && ItemWear.durability(pickaxe) < (mending ? REPAIRED : below)
                && (isBottle(self.getOffHandStack()) || find(self, 0, PlayerInventory.MAIN_SIZE, PickaxeCare::isBottle) >= 0);
    }

    private void mend(MinecraftClient client, ClientPlayerEntity self, int pickaxe) {
        if (!mending) {
            mending = true;
            thrown = 0;
            lastDamage = self.getInventory().getStack(pickaxe).getDamage();
        }
        if (!isBottle(self.getOffHandStack())) {
            if (bottlesFrom >= 0) {
                // The first stack is used up: the old offhand item goes back before the next stack comes.
                giveBack(client, self);
                return;
            }
            bottlesFrom = find(self, 0, PlayerInventory.MAIN_SIZE, PickaxeCare::isBottle);
            displaced = self.getOffHandStack().copy();
            click(client, self, bottlesFrom, PlayerInventory.OFF_HAND_SLOT);
            return;
        }
        self.getInventory().setSelectedSlot(pickaxe);
        if (!Aim.turn(self, self.getYaw(), 90)) {
            return;
        }
        int damage = self.getInventory().getStack(pickaxe).getDamage();
        if (damage < lastDamage) {
            thrown = 0;
        }
        lastDamage = damage;
        if (++thrown > WASTED) {
            useless = true;
            return;
        }
        client.interactionManager.interactItem(self, Hand.OFF_HAND);
        self.swingHand(Hand.OFF_HAND);
        wait = THROW_WAIT;
    }

    private void giveBack(MinecraftClient client, ClientPlayerEntity self) {
        // Only if it's still where it went: the player may have moved it.
        if (ItemStack.areEqual(self.getInventory().getStack(bottlesFrom), displaced)) {
            click(client, self, bottlesFrom, PlayerInventory.OFF_HAND_SLOT);
        }
        bottlesFrom = -1;
        displaced = ItemStack.EMPTY;
    }

    private static boolean isBottle(ItemStack stack) {
        return stack.isOf(Items.EXPERIENCE_BOTTLE);
    }

    private static int find(ClientPlayerEntity self, int from, int to, Predicate<ItemStack> wanted) {
        for (int i = from; i < to; i++) {
            if (wanted.test(self.getInventory().getStack(i))) {
                return i;
            }
        }
        return -1;
    }

    /** Swaps an inventory place with a hotbar place or the offhand. */
    private void click(MinecraftClient client, ClientPlayerEntity self, int index, int button) {
        if (self.currentScreenHandler == self.playerScreenHandler) {
            // In the inventory screen the hotbar comes last.
            int slot = index < HOTBAR ? PlayerInventory.MAIN_SIZE + index : index;
            client.interactionManager.clickSlot(self.playerScreenHandler.syncId, slot, button, SlotActionType.SWAP, self);
        }
        wait = CLICK_WAIT;
    }
}
