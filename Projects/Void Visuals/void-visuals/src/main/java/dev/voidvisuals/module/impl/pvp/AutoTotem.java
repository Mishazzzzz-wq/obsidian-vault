package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.List;

/**
 * Moves a totem of undying from the inventory to the offhand, always or only when low on health.
 *
 * <p>Off by default: most servers ban it. It does nothing to hide itself.
 */
public final class AutoTotem extends Module {
    private static final String ALWAYS = "Always";
    private static final String LOW = "Low Health";
    /** The offhand, as the button of a swap click. */
    private static final int OFFHAND = PlayerInventory.OFF_HAND_SLOT;
    /** Ticks between two clicks, so a server that refuses one isn't flooded. */
    private static final int WAIT = 3;
    /** Health above the limit before the old item comes back, so it doesn't switch back and forth. */
    private static final float RECOVERED = 4;
    /** Blocks that can be fallen without damage. */
    private static final double SAFE_FALL = 3;

    private final ModeSetting when = addSetting(new ModeSetting("When",
            "Always: keeps a totem in your offhand · Low Health: only when you need it", ALWAYS, List.of(ALWAYS, LOW)));
    private final NumberSetting health = addSetting(new NumberSetting("Health",
            "Takes a totem at this health or lower, or before a fall that would leave you there", 5, 1, 9.5, 0.5)
            .suffix(" hearts").visibleWhen(this::onlyLow));
    private final BooleanSetting putBack = addSetting(new BooleanSetting("Put Back",
            "Returns the item you had in your offhand once you've healed", true).visibleWhen(this::onlyLow));
    private final BooleanSetting warn = addSetting(new BooleanSetting("Warn", "Says when you've run out of totems", true));
    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Auto Totem on or off", KeybindSetting.UNBOUND));

    private int wait;
    private boolean hadTotem;
    /** A totem was used with a chest open: the server doesn't say then that the offhand is empty now. */
    private boolean usedUp;
    /** What the first totem replaced, and where in the inventory it went. */
    private ItemStack replaced = ItemStack.EMPTY;
    private int replacedAt;

    public AutoTotem() {
        super("Auto Totem", "Puts totems in your offhand for you (most servers ban this)", Category.PVP, false);
        VoidVisuals.events().subscribe(Events.TotemPop.class, e -> {
            ClientPlayerEntity self = MinecraftClient.getInstance().player;
            // A totem in the main hand is used first, and then the offhand still has its own.
            if (isEnabled() && e.entity == self && !self.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
                usedUp = self.currentScreenHandler != self.playerScreenHandler;
            }
        });
    }

    @Override
    protected void onEnable() {
        Notifications.push("Auto Totem: anti-cheats may flag you for this");
    }

    @Override
    protected void onDisable() {
        replaced = ItemStack.EMPTY;
        hadTotem = false;
        usedUp = false;
        wait = 0;
    }

    private boolean onlyLow() {
        return when.get().equals(LOW);
    }

    @Override
    public void onTick() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity self = client.player;
        if (self == null || self.isDead()) {
            replaced = ItemStack.EMPTY;
            hadTotem = false;
            return;
        }
        // Creative has its own inventory screen, which doesn't take these clicks.
        if (self.isSpectator() || self.isInCreativeMode() || --wait > 0) {
            return;
        }
        if (Modules.BASE_HUNTER.usesOffhand()) {
            return; // XP bottles for the pickaxe; the totem comes back right after.
        }
        boolean holds = !usedUp && self.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        float left = self.getHealth() + self.getAbsorptionAmount();
        double limit = health.get() * 2;
        boolean needed = !onlyLow() || left <= limit || left - Math.max(0, self.fallDistance - SAFE_FALL) <= limit;
        if (needed && !holds) {
            takeTotem(client, self);
        } else if (!needed && putBack.get() && !replaced.isEmpty() && left >= Math.min(limit + RECOVERED, self.getMaxHealth())) {
            // Only if it's still where it went: the player may have moved it.
            if (ItemStack.areEqual(self.getInventory().getStack(replacedAt), replaced)) {
                swap(client, self, replacedAt);
            }
            replaced = ItemStack.EMPTY;
        }
        hadTotem |= holds;
    }

    private void takeTotem(MinecraftClient client, ClientPlayerEntity self) {
        PlayerInventory inventory = self.getInventory();
        int from = -1;
        // From the back: totems in the hotbar are used last.
        for (int i = PlayerInventory.MAIN_SIZE - 1; i >= 0 && from < 0; i--) {
            from = inventory.getStack(i).isOf(Items.TOTEM_OF_UNDYING) ? i : -1;
        }
        if (from < 0) {
            if (hadTotem && warn.get()) {
                Notifications.push("Auto Totem: no totems left");
            }
            hadTotem = false;
            usedUp = false;
            return;
        }
        ItemStack old = usedUp ? ItemStack.EMPTY : self.getOffHandStack().copy();
        usedUp = false;
        if (swap(client, self, from) && !old.isEmpty() && replaced.isEmpty()) {
            replaced = old;
            replacedAt = from;
        }
    }

    /** Swaps an inventory place with the offhand, also while a chest is open. */
    private boolean swap(MinecraftClient client, ClientPlayerEntity self, int index) {
        for (Slot slot : self.currentScreenHandler.slots) {
            if (slot.inventory == self.getInventory() && slot.getIndex() == index) {
                client.interactionManager.clickSlot(self.currentScreenHandler.syncId, slot.id, OFFHAND, SlotActionType.SWAP, self);
                wait = WAIT;
                return true;
            }
        }
        return false;
    }
}
