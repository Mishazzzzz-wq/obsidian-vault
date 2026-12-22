package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.KeybindSetting;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.World;

/**
 * One click on a respawn anchor, with anything in your hand, puts in glowstone from your hotbar and blows it up. It only
 * extends clicks you make yourself (see ClientPlayerInteractionManagerMixin).
 *
 * <p>Off by default: this automates part of a fight, which many servers ban. It does nothing to hide that.
 */
public final class AutoAnchor extends Module {
    private static final int NONE = -1;

    public final KeybindSetting toggleKey = addSetting(new KeybindSetting("Toggle Key", "Turns Auto Anchor on or off", KeybindSetting.UNBOUND));

    /** True while a held use key repeats, which isn't a new click: placing an anchor would set it off at once. */
    private boolean repeating;
    /** True while this module makes its own clicks. */
    private boolean busy;

    public AutoAnchor() {
        super("Auto Anchor", "Click an anchor once to charge it and blow it up (many servers ban this)", Category.PVP, false);
    }

    @Override
    protected void onEnable() {
        Notifications.push("Auto Anchor: anti-cheats may flag you for this");
    }

    public void setRepeating(boolean repeating) {
        this.repeating = repeating;
    }

    /** Before a click on a block is sent. Returns the result if this module took the click over, else null. */
    public ActionResult onClick(ClientPlayerEntity self, Hand hand, BlockHitResult hit) {
        World world = self.getEntityWorld();
        // In the Nether anchors don't explode. Sneaking would place the item instead.
        if (!isEnabled() || busy || repeating || hand != Hand.MAIN_HAND || self.isSpectator() || self.shouldCancelInteraction()
                || world.getRegistryKey() == World.NETHER) {
            return null;
        }
        BlockState state = world.getBlockState(hit.getBlockPos());
        // Glowstone in the offhand would go into the anchor instead of setting it off.
        if (!state.isOf(Blocks.RESPAWN_ANCHOR) || self.getOffHandStack().isOf(Items.GLOWSTONE)) {
            return null;
        }
        PlayerInventory inventory = self.getInventory();
        int before = inventory.getSelectedSlot();
        boolean charged = state.get(RespawnAnchorBlock.CHARGES) > 0;
        int glowstone = charged ? NONE : Shieldbreaker.hotbarSlot(self, stack -> stack.isOf(Items.GLOWSTONE));
        int other = self.getMainHandStack().isOf(Items.GLOWSTONE)
                ? Shieldbreaker.hotbarSlot(self, stack -> !stack.isOf(Items.GLOWSTONE)) : before;
        if (!charged && glowstone == NONE || other == NONE) {
            return null;
        }
        busy = true;
        try {
            if (!charged) {
                click(self, glowstone, hit);
            }
            return click(self, other, hit);
        } finally {
            busy = false;
            inventory.setSelectedSlot(before);
        }
    }

    /** The game sends the new slot itself, right before the click. */
    private static ActionResult click(ClientPlayerEntity self, int slot, BlockHitResult hit) {
        self.getInventory().setSelectedSlot(slot);
        return MinecraftClient.getInstance().interactionManager.interactBlock(self, Hand.MAIN_HAND, hit);
    }
}
