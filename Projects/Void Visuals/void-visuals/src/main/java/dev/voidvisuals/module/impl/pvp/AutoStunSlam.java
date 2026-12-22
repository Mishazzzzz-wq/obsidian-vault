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
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Stun slam: when you hit a player whose shield would block it, hits with an axe to disable the shield,
 * then with a mace, and goes back to the item you were holding. The mace hit comes at once, or, when you are in
 * the air but haven't fallen far enough for a smash yet, as soon as you have. It only extends attacks you make
 * yourself (see ClientPlayerInteractionManagerMixin, and SpearAttackMixin for spears).
 *
 * <p>Off by default: this automates part of a fight, which many servers ban. It does nothing to hide that.
 */
public final class AutoStunSlam extends Module {
    private static final int NONE = -1;

    /** The longest wait for a smash, in ticks. A disabled shield stays down for 100. */
    private static final int MAX_WAIT = 30;

    // Not "Only When Falling", the old name: it was on by default, and saved settings would bring that back.
    private final BooleanSetting smashOnly = addSetting(new BooleanSetting("Smash Only",
            "Only act once you've fallen over 1.5 blocks. Off: the mace always follows the axe, but hits weakly without a fall", false));

    /** Set between the axe hit and the mace hit of one attack. */
    private int previousSlot = NONE;
    private int maceSlot = NONE;
    /** True while the mace hit is being sent; neither shield module may change that one. */
    private boolean slamming;
    /** The player whose shield was just broken, while the mace waits for the fall. */
    private Entity waitingFor;
    private PlayerEntity waitingSelf;
    private int waited;

    public AutoStunSlam() {
        super("Auto Stun Slam", "Breaks a shield with your axe, then hits with your mace (many servers ban this)", Category.PVP, false);
    }

    @Override
    protected void onEnable() {
        Notifications.push("Auto Stun Slam: anti-cheats may flag you for this");
    }

    @Override
    protected void onDisable() {
        stopWaiting();
    }

    /** Whether this module would take over an attack on the target. */
    public boolean wants(PlayerEntity self, Entity target) {
        boolean aura = Modules.ATTACK_AURA.isAttacking();
        if (!(isEnabled() || aura) || self.isSpectator() || !Shieldbreaker.shieldBlocks(target, self)
                || ((aura || smashOnly.get()) && !MaceItem.shouldDealAdditionalDamage(self))) {
            return false;
        }
        return axeSlot(self) >= 0 && maceSlot(self) >= 0;
    }

    /** Before the attack is sent. Returns whether this module takes the attack over. */
    public boolean beforeAttack(PlayerEntity self, Entity target) {
        // A click while the mace waits is just another hit; whatever it does, the wait is over.
        stopWaiting();
        if (!wants(self, target)) {
            return false;
        }
        previousSlot = self.getInventory().getSelectedSlot();
        maceSlot = maceSlot(self);
        self.getInventory().setSelectedSlot(axeSlot(self));
        return true;
    }

    private static int axeSlot(PlayerEntity self) {
        return Shieldbreaker.hotbarSlot(self, stack -> stack.isIn(ItemTags.AXES));
    }

    private static int maceSlot(PlayerEntity self) {
        return Shieldbreaker.hotbarSlot(self, stack -> stack.isOf(Items.MACE));
    }

    /** After the axe hit was sent: the mace hit, now or once the fall is long enough, then back to the original item. */
    public void afterAttack(PlayerEntity self, Entity target) {
        if (maceSlot == NONE) {
            return;
        }
        self.getInventory().setSelectedSlot(maceSlot);
        if (!MaceItem.shouldDealAdditionalDamage(self) && isInAir(self)) {
            waitingFor = target;
            waitingSelf = self;
            waited = 0;
            return;
        }
        slam(self, target);
    }

    @Override
    public void onTick() {
        if (waitingFor == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        // You switched items, died or changed worlds.
        if (client.player != waitingSelf || !waitingSelf.isAlive() || !waitingFor.isAlive() || waitingFor.isRemoved()
                || waitingSelf.getInventory().getSelectedSlot() != maceSlot) {
            stopWaiting();
            return;
        }
        boolean over = !isInAir(waitingSelf) || ++waited >= MAX_WAIT;
        boolean aimed = client.currentScreen == null && client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() == waitingFor;
        if (aimed && (over || MaceItem.shouldDealAdditionalDamage(waitingSelf))) {
            PlayerEntity self = waitingSelf;
            slam(self, waitingFor);
            self.swingHand(Hand.MAIN_HAND);
        } else if (over) {
            stopWaiting();
        }
    }

    private void slam(PlayerEntity self, Entity target) {
        int back = previousSlot;
        // Cleared first: the mace hit comes through beforeAttack and afterAttack again.
        clear();
        slamming = true;
        try {
            MinecraftClient.getInstance().interactionManager.attackEntity(self, target);
        } finally {
            slamming = false;
            self.getInventory().setSelectedSlot(back);
        }
    }

    /** Goes back to the original item without a mace hit, unless you picked another one meanwhile. */
    private void stopWaiting() {
        if (waitingFor != null && waitingSelf.getInventory().getSelectedSlot() == maceSlot) {
            waitingSelf.getInventory().setSelectedSlot(previousSlot);
        }
        clear();
    }

    private void clear() {
        previousSlot = NONE;
        maceSlot = NONE;
        waitingFor = null;
        waitingSelf = null;
    }

    private static boolean isInAir(PlayerEntity self) {
        return !self.isOnGround() && !self.isTouchingWater() && !self.isInLava() && !self.isClimbing() && !self.isGliding()
                && !self.hasVehicle() && !self.getAbilities().flying;
    }

    public boolean isSlamming() {
        return slamming;
    }
}
