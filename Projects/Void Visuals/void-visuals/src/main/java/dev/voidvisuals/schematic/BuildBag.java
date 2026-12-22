package dev.voidvisuals.schematic;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

/** The blocks the builder carries. Fetches them from the inventory into the hotbar. */
public final class BuildBag {
    private static final int HOTBAR = 9;
    private static final int MAIN = 36;

    /** When each hotbar place was last built from. */
    private final int[] used = new int[HOTBAR];
    private boolean moved;

    public static int count(ClientPlayerEntity self, Item item) {
        int count = 0;
        for (int i = 0; i < MAIN; i++) {
            ItemStack stack = self.getInventory().getStack(i);
            count += stack.isOf(item) ? stack.getCount() : 0;
        }
        return count;
    }

    /** Whether the last {@link #select} took something out of the inventory. */
    public boolean hasMoved() {
        return moved;
    }

    /** Takes an item in hand, from the inventory if the hotbar has none. Returns whether it could. */
    public boolean select(MinecraftClient client, ClientPlayerEntity self, Item item) {
        moved = false;
        PlayerInventory inventory = self.getInventory();
        int slot = self.getMainHandStack().isOf(item) ? inventory.getSelectedSlot() : find(inventory, item, 0, HOTBAR);
        if (slot < 0) {
            int from = find(inventory, item, HOTBAR, MAIN);
            if (from < 0 || self.currentScreenHandler != self.playerScreenHandler) {
                return false;
            }
            slot = room(inventory);
            client.interactionManager.clickSlot(self.playerScreenHandler.syncId, from, slot, SlotActionType.SWAP, self);
            moved = true;
        }
        inventory.setSelectedSlot(slot);
        used[slot] = self.age;
        return true;
    }

    private static int find(PlayerInventory inventory, Item item, int from, int to) {
        for (int i = from; i < to; i++) {
            if (inventory.getStack(i).isOf(item)) {
                return i;
            }
        }
        return -1;
    }

    /** An empty hotbar place, else the blocks used longest ago, else the last thing that isn't a tool or weapon. */
    private int room(PlayerInventory inventory) {
        int blocks = -1;
        int other = HOTBAR - 1;
        for (int i = 0; i < HOTBAR; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty()) {
                return i;
            }
            if (stack.getItem() instanceof BlockItem) {
                if (blocks < 0 || used[i] < used[blocks]) {
                    blocks = i;
                }
            } else if (!stack.isDamageable()) {
                other = i;
            }
        }
        return blocks >= 0 ? blocks : other;
    }

    public void reset() {
        java.util.Arrays.fill(used, 0);
    }
}
