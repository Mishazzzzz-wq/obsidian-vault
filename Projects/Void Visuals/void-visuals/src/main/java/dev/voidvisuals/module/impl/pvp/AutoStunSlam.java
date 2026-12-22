package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BooleanSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.item.MaceItem;
import net.minecraft.registry.tag.ItemTags;

/**
 * Stun slam: when you hit a player whose shield would block it, hits with an axe to disable the shield,
 * then at once with a mace, and goes back to the item you were holding. It only extends attacks you make
 * yourself (see ClientPlayerInteractionManagerMixin).
 *
 * <p>Off by default: this automates part of a fight, which many servers ban. It does nothing to hide that.
 */
public final class AutoStunSlam extends Module {
    private static final int NONE = -1;

    private final BooleanSetting onlyFalling = addSetting(new BooleanSetting("Only When Falling",
            "Only act when you've fallen far enough for a mace smash (over 1.5 blocks)", true));

    /** Set between the axe hit and the mace hit of one attack. */
    private int previousSlot = NONE;
    private int maceSlot = NONE;
    /** True while the mace hit is being sent; neither shield module may change that one. */
    private boolean slamming;

    public AutoStunSlam() {
        super("Auto Stun Slam", "Breaks a shield with your axe, then hits with your mace (many servers ban this)", Category.PVP, false);
    }

    @Override
    protected void onEnable() {
        Notifications.push("Auto Stun Slam: anti-cheats may flag you for this");
    }

    /** Before the attack is sent. Returns whether this module takes the attack over. */
    public boolean beforeAttack(PlayerEntity self, Entity target) {
        boolean aura = Modules.ATTACK_AURA.isAttacking();
        if (!(isEnabled() || aura) || self.isSpectator() || !Shieldbreaker.shieldBlocks(target, self)
                || ((aura || onlyFalling.get()) && !MaceItem.shouldDealAdditionalDamage(self))) {
            return false;
        }
        int axe = Shieldbreaker.hotbarSlot(self, stack -> stack.isIn(ItemTags.AXES));
        int mace = Shieldbreaker.hotbarSlot(self, stack -> stack.isOf(Items.MACE));
        if (axe < 0 || mace < 0) {
            return false;
        }
        previousSlot = self.getInventory().getSelectedSlot();
        maceSlot = mace;
        self.getInventory().setSelectedSlot(axe);
        return true;
    }

    /** After the axe hit was sent: the mace hit, then back to the original item. */
    public void afterAttack(PlayerEntity self, Entity target) {
        if (maceSlot == NONE) {
            return;
        }
        int back = previousSlot;
        self.getInventory().setSelectedSlot(maceSlot);
        // Cleared first: the mace hit comes through here again.
        previousSlot = NONE;
        maceSlot = NONE;
        slamming = true;
        try {
            MinecraftClient.getInstance().interactionManager.attackEntity(self, target);
        } finally {
            slamming = false;
            self.getInventory().setSelectedSlot(back);
        }
    }

    public boolean isSlamming() {
        return slamming;
    }
}
