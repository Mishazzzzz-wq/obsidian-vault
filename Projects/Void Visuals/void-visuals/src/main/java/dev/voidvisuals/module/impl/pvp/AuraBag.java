package dev.voidvisuals.module.impl.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

import java.util.function.Predicate;

/** Brings potions and bottles from the inventory to the hotbar for Attack Aura, and puts what had to make room back. */
final class AuraBag {
    private static final int HOTBAR = 9;
    private static final int MAIN = 36;
    /** Ticks without another use before a borrowed place is given back. */
    private static final int GIVE_BACK = 40;

    private final AttackAura aura;
    /** The hotbar place that was borrowed, or -1, and where its item waits in the inventory. */
    private int borrowed = -1;
    private int waiting;
    private ItemStack displaced = ItemStack.EMPTY;
    private int unused;

    AuraBag(AttackAura aura) {
        this.aura = aura;
    }

    void tick(MinecraftClient client, ClientPlayerEntity self) {
        if (borrowed < 0 || (++unused < GIVE_BACK && !self.getInventory().getStack(borrowed).isEmpty())) {
            return;
        }
        // Only if it's still there: the player or a death may have moved it.
        if (ItemStack.areItemsEqual(self.getInventory().getStack(waiting), displaced)) {
            swap(client, self, waiting, borrowed);
        }
        borrowed = -1;
    }

    /** The hotbar place of a wanted item, which is fetched from the inventory if need be, or -1. */
    int take(MinecraftClient client, ClientPlayerEntity self, Predicate<ItemStack> wanted) {
        int slot = AttackAura.slot(self, wanted);
        if (slot >= 0) {
            unused = slot == borrowed ? 0 : unused;
            return slot;
        }
        if (self.currentScreenHandler != self.playerScreenHandler) {
            return -1;
        }
        for (int from = HOTBAR; from < MAIN; from++) {
            if (wanted.test(self.getInventory().getStack(from))) {
                int to = room(self);
                if (to >= 0) {
                    ItemStack old = self.getInventory().getStack(to);
                    if (!old.isEmpty()) {
                        borrowed = to;
                        waiting = from;
                        displaced = old.copy();
                        unused = 0;
                    }
                    swap(client, self, from, to);
                }
                return to;
            }
        }
        return -1;
    }

    /** An empty hotbar place, or else the last one that isn't the weapon. Only one is borrowed at a time. */
    private int room(ClientPlayerEntity self) {
        for (int i = 0; i < HOTBAR; i++) {
            if (self.getInventory().getStack(i).isEmpty()) {
                return i;
            }
        }
        if (borrowed >= 0) {
            return -1;
        }
        return aura.weapon(self) == HOTBAR - 1 ? HOTBAR - 2 : HOTBAR - 1;
    }

    private static void swap(MinecraftClient client, ClientPlayerEntity self, int from, int hotbar) {
        client.interactionManager.clickSlot(self.playerScreenHandler.syncId, from, hotbar, SlotActionType.SWAP, self);
    }
}
