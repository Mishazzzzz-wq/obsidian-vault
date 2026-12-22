package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.Vec3d;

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

    /** Before the attack is sent. The game sends the new slot itself, right before the attack. */
    public void beforeAttack(PlayerEntity self, Entity target) {
        previousSlot = NONE;
        if (!isEnabled() || self.isSpectator() || !(target instanceof PlayerEntity player) || !blocksHitFrom(player, self)) {
            return;
        }
        PlayerInventory inventory = self.getInventory();
        if (self.getMainHandStack().isIn(ItemTags.AXES) || (onlyWithSword.get() && !self.getMainHandStack().isIn(ItemTags.SWORDS))) {
            return;
        }
        for (int slot = 0; slot < PlayerInventory.getHotbarSize(); slot++) {
            if (inventory.getStack(slot).isIn(ItemTags.AXES)) {
                previousSlot = inventory.getSelectedSlot();
                inventory.setSelectedSlot(slot);
                return;
            }
        }
    }

    public void afterAttack(PlayerEntity self) {
        if (previousSlot != NONE && switchBack.get()) {
            self.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = NONE;
    }

    /** A raised shield covers the half circle in front of the player, whatever their pitch. */
    private static boolean blocksHitFrom(PlayerEntity player, PlayerEntity attacker) {
        if (!player.isBlocking()) {
            return false;
        }
        Vec3d facing = Vec3d.fromPolar(0, player.getHeadYaw());
        Vec3d toAttacker = attacker.getEntityPos().subtract(player.getEntityPos());
        return facing.x * toAttacker.x + facing.z * toAttacker.z > 0;
    }
}
