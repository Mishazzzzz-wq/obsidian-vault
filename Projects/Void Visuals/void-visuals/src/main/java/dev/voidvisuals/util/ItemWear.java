package dev.voidvisuals.util;

import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;

/** How worn an item is, and whether XP repairs it. */
public final class ItemWear {
    private ItemWear() {
    }

    /** Whether the item is damaged and has Mending. */
    public static boolean takesXp(ItemStack stack) {
        return stack.isDamaged() && EnchantmentHelper.hasAnyEnchantmentsWith(stack, EnchantmentEffectComponentTypes.REPAIR_WITH_XP);
    }

    /** The share of its uses that is left, from 0 to 1. */
    public static float durability(ItemStack stack) {
        return 1f - (float) stack.getDamage() / stack.getMaxDamage();
    }
}
