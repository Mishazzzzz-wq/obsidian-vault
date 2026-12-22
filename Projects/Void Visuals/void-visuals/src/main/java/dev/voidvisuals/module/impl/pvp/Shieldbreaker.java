package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.BooleanSetting;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.Vec3d;

import java.util.function.Predicate;

/**
 * When you attack a player whose shield would block the hit, hits with an axe from your hotbar instead,
 * which disables the shield. It only changes attacks you make yourself (see ClientPlayerInteractionManagerMixin).
 *
 * <p>Off by default: this automates part of a fight, which many servers ban. It does nothing to hide that.
 */
public final class Shieldbreaker extends Module {
    private static final int NONE = -1;

    private final BooleanSetting switchBack = addSetting(new BooleanSetting("Switch Back",
            "Go back to the item you were holding after the hit", true));
    private final BooleanSetting onlyWithSword = addSetting(new BooleanSetting("Only With Sword",
            "Only act while you're holding a sword", true));

    /** The hotbar slot to go back to after the current attack, or {@link #NONE}. */
    private int previousSlot = NONE;

    public Shieldbreaker() {
        super("Shieldbreaker", "Hits blocking players with your axe (many servers ban this: check the rules)", Category.PVP, false);
    }

    /** Whether this module would switch to an axe for an attack on the target. */
    public boolean wants(PlayerEntity self, Entity target) {
        boolean aura = Modules.ATTACK_AURA.isAttacking();
        if (!(isEnabled() || aura) || self.isSpectator() || !shieldBlocks(target, self)) {
            return false;
        }
        if (self.getMainHandStack().isIn(ItemTags.AXES) || (!aura && onlyWithSword.get() && !self.getMainHandStack().isIn(ItemTags.SWORDS))) {
            return false;
        }
        return hotbarSlot(self, stack -> stack.isIn(ItemTags.AXES)) >= 0;
    }

    /** Before the attack is sent. The game sends the new slot itself, right before the attack. */
    public void beforeAttack(PlayerEntity self, Entity target) {
        previousSlot = NONE;
        if (wants(self, target)) {
            previousSlot = self.getInventory().getSelectedSlot();
            self.getInventory().setSelectedSlot(hotbarSlot(self, stack -> stack.isIn(ItemTags.AXES)));
        }
    }

    public void afterAttack(PlayerEntity self) {
        if (previousSlot != NONE && (switchBack.get() || Modules.ATTACK_AURA.isAttacking())) {
            self.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = NONE;
    }

    /** The leftmost hotbar slot with a matching item, or -1. */
    static int hotbarSlot(PlayerEntity self, Predicate<ItemStack> wanted) {
        for (int slot = 0; slot < PlayerInventory.getHotbarSize(); slot++) {
            if (wanted.test(self.getInventory().getStack(slot))) {
                return slot;
            }
        }
        return -1;
    }

    /**
     * Whether the target is a player whose shield would block a hit from the attacker. A raised shield
     * covers the half circle in front of the player, whatever their pitch.
     */
    static boolean shieldBlocks(Entity target, PlayerEntity attacker) {
        if (!(target instanceof PlayerEntity player) || !holdsShieldUp(player)) {
            return false;
        }
        Vec3d facing = Vec3d.fromPolar(0, player.getHeadYaw());
        Vec3d toAttacker = attacker.getEntityPos().subtract(player.getEntityPos());
        return facing.x * toAttacker.x + facing.z * toAttacker.z > 0;
    }

    /**
     * Like {@link PlayerEntity#isBlocking()}, but also right when another player swaps to a shield and raises it at
     * once: "using an item" can then arrive before the item itself, and the game never fills in which item it is.
     */
    private static boolean holdsShieldUp(PlayerEntity player) {
        return player.isBlocking() || (player.isUsingItem() && player.getActiveItem().isEmpty()
                && player.getStackInHand(player.getActiveHand()).contains(DataComponentTypes.BLOCKS_ATTACKS));
    }
}
