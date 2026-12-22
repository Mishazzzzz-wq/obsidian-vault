package dev.voidvisuals.module.impl.pvp;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.EnchantmentEffectComponentTypes;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;

import java.util.List;

/** Looks after the player for Attack Aura: potions, food, mending armor and putting armor on. */
final class AuraCare {
    /** Mending starts with nobody this close, and stops when someone comes this close. */
    private static final double MEND_FROM = 12;
    private static final double MEND_UNTIL = 9;
    /** Armor is done, or not worth repairing, from this share of its durability. */
    private static final float REPAIRED = 0.9f;
    /** Below 18 hunger, health stops coming back; at 6 or less, no sprinting. */
    private static final int HUNGRY = 17;
    private static final int STARVING = 6;
    private static final double SAFE_TO_DRINK = 8;
    /** Effects are renewed with this many ticks left. */
    private static final int RENEW = 100;
    /** Ticks for a thrown potion to land and the server to answer, and between two bottles of XP. */
    private static final int POTION_WAIT = 15;
    private static final int XP_WAIT = 4;
    private static final List<RegistryEntry<StatusEffect>> BUFFS =
            List.of(StatusEffects.STRENGTH, StatusEffects.SPEED, StatusEffects.FIRE_RESISTANCE);
    /** Armor by its slot in the inventory screen: 5 is the head, 8 the feet. */
    private static final List<TagKey<Item>> ARMOR =
            List.of(ItemTags.HEAD_ARMOR, ItemTags.CHEST_ARMOR, ItemTags.LEG_ARMOR, ItemTags.FOOT_ARMOR);
    private static final int FIRST_ARMOR_SLOT = 5;

    private final AttackAura aura;
    private final AuraItems items;
    private final AuraBag bag;
    private boolean mending;
    private int potionWait;
    private int xpWait;

    AuraCare(AttackAura aura, AuraItems items, AuraBag bag) {
        this.aura = aura;
        this.items = items;
        this.bag = bag;
    }

    void tickTimers() {
        potionWait--;
        xpWait--;
    }

    void stop() {
        mending = false;
    }

    /** Throws a healing potion at your own feet, which is faster than an apple. */
    PlayerInput healingPotion(MinecraftClient client, ClientPlayerEntity self) {
        return aura.potions() ? splash(client, self, StatusEffects.INSTANT_HEALTH) : null;
    }

    /** Whether a potion was just thrown, so its healing may still be on the way. */
    boolean potionOnTheWay() {
        return potionWait > 0;
    }

    /** Renews Strength, Speed and Fire Resistance shortly before they run out. */
    PlayerInput buffs(MinecraftClient client, ClientPlayerEntity self, double distance) {
        if (!aura.potions()) {
            return null;
        }
        for (RegistryEntry<StatusEffect> effect : BUFFS) {
            StatusEffectInstance active = self.getStatusEffect(effect);
            if (active != null && (active.isInfinite() || active.getDuration() > RENEW)) {
                continue;
            }
            PlayerInput input = splash(client, self, effect);
            if (input != null) {
                return input;
            }
            int drink = AttackAura.slot(self, s -> s.isOf(Items.POTION) && gives(s, effect));
            if (drink >= 0 && distance > SAFE_TO_DRINK) {
                items.consume(client, self, drink);
                return AuraItems.STAND;
            }
        }
        return null;
    }

    private PlayerInput splash(MinecraftClient client, ClientPlayerEntity self, RegistryEntry<StatusEffect> effect) {
        if (potionWait > 0) {
            return null;
        }
        int slot = bag.take(client, self, s -> s.isOf(Items.SPLASH_POTION) && gives(s, effect));
        if (slot < 0) {
            return null;
        }
        items.release(client);
        AttackAura.select(self, slot);
        if (AttackAura.turn(self, self.getYaw(), 90)) {
            throwHeld(client, self);
            potionWait = POTION_WAIT;
        }
        return AuraItems.STAND;
    }

    private static boolean gives(ItemStack stack, RegistryEntry<StatusEffect> effect) {
        PotionContentsComponent potion = stack.get(DataComponentTypes.POTION_CONTENTS);
        if (potion != null) {
            for (StatusEffectInstance instance : potion.getEffects()) {
                if (instance.getEffectType().equals(effect)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Eats before hunger stops healing, but never in someone's face unless too hungry to sprint. */
    PlayerInput food(MinecraftClient client, ClientPlayerEntity self, double distance) {
        int hunger = self.getHungerManager().getFoodLevel();
        if (hunger > (distance > SAFE_TO_DRINK ? HUNGRY : STARVING)) {
            return null;
        }
        int best = -1;
        float bestSaturation = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = self.getInventory().getStack(i);
            FoodComponent food = stack.get(DataComponentTypes.FOOD);
            ConsumableComponent consumable = stack.get(DataComponentTypes.CONSUMABLE);
            // Food with side effects is either a golden apple, kept for fights, or bad for you.
            if (food != null && consumable != null && consumable.onConsumeEffects().isEmpty() && food.saturation() > bestSaturation) {
                best = i;
                bestSaturation = food.saturation();
            }
        }
        if (best < 0) {
            return null;
        }
        items.consume(client, self, best);
        return AuraItems.STAND;
    }

    /**
     * Repairs Mending armor with bottles o' enchanting while nobody is near. Pieces that are nearly whole come off
     * first, so the XP goes to the worn ones.
     */
    PlayerInput mend(MinecraftClient client, ClientPlayerEntity self, double nearest) {
        boolean wanted = aura.smartMend() && nearest >= (mending ? MEND_UNTIL : MEND_FROM)
                && worstArmor(self) < (mending ? REPAIRED : aura.mendBelow());
        int bottle = wanted ? bag.take(client, self, s -> s.isOf(Items.EXPERIENCE_BOTTLE)) : -1;
        if (bottle < 0) {
            mending = false;
            return null;
        }
        items.release(client);
        if (!mending) {
            mending = true;
            for (int i = 0; i < ARMOR.size(); i++) {
                ItemStack piece = armor(self, i);
                if (takesXp(piece) && durability(piece) >= REPAIRED && self.getInventory().getEmptySlot() >= 0) {
                    quickMove(client, self, FIRST_ARMOR_SLOT + i);
                }
            }
        }
        AttackAura.select(self, bottle);
        if (AttackAura.turn(self, self.getYaw(), 90) && xpWait <= 0) {
            throwHeld(client, self);
            xpWait = XP_WAIT;
        }
        return AuraItems.STAND;
    }

    /** Puts armor from the inventory on empty armor slots, the sturdiest first. */
    void wearArmor(MinecraftClient client, ClientPlayerEntity self) {
        if (mending) {
            return;
        }
        for (int i = 0; i < ARMOR.size(); i++) {
            if (!armor(self, i).isEmpty()) {
                continue;
            }
            int best = -1;
            int bestDurability = 0;
            for (int slot = 9; slot < 45; slot++) {
                ItemStack stack = self.playerScreenHandler.getSlot(slot).getStack();
                if (stack.isIn(ARMOR.get(i)) && stack.getMaxDamage() > bestDurability) {
                    best = slot;
                    bestDurability = stack.getMaxDamage();
                }
            }
            if (best >= 0) {
                quickMove(client, self, best);
            }
        }
    }

    private static float worstArmor(ClientPlayerEntity self) {
        float worst = 1;
        for (int i = 0; i < ARMOR.size(); i++) {
            ItemStack piece = armor(self, i);
            if (takesXp(piece)) {
                worst = Math.min(worst, durability(piece));
            }
        }
        return worst;
    }

    private static boolean takesXp(ItemStack stack) {
        return stack.isDamaged() && EnchantmentHelper.hasAnyEnchantmentsWith(stack, EnchantmentEffectComponentTypes.REPAIR_WITH_XP);
    }

    private static float durability(ItemStack stack) {
        return 1f - (float) stack.getDamage() / stack.getMaxDamage();
    }

    private static ItemStack armor(PlayerEntity self, int index) {
        return self.playerScreenHandler.getSlot(FIRST_ARMOR_SLOT + index).getStack();
    }

    private static void quickMove(MinecraftClient client, ClientPlayerEntity self, int slot) {
        client.interactionManager.clickSlot(self.playerScreenHandler.syncId, slot, 0, SlotActionType.QUICK_MOVE, self);
    }

    private static void throwHeld(MinecraftClient client, ClientPlayerEntity self) {
        client.interactionManager.interactItem(self, Hand.MAIN_HAND);
        self.swingHand(Hand.MAIN_HAND);
    }
}
