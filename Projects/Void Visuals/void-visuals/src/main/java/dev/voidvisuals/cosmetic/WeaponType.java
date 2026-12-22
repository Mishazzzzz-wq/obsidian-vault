package dev.voidvisuals.cosmetic;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;

/**
 * The held weapons whose look can be changed. Each type has its own wardrobe slot, and its own size
 * slider in the Cosmetics module that works with and without a cosmetic on.
 */
public enum WeaponType {
    SWORD(Slot.WEAPONS, Items.DIAMOND_SWORD, 0.22f, 0.22f, 0.5f, true, 0.7f),
    AXE(Slot.AXES, Items.DIAMOND_AXE, 0.22f, 0.22f, 0.5f, true, 0.7f),
    MACE(Slot.MACES, Items.MACE, 0.22f, 0.22f, 0.5f, true, 0.55f),
    /** Held as a 3D model around the middle of its shaft, pointing up, instead of as a sprite. */
    TRIDENT(Slot.TRIDENTS, Items.TRIDENT, 0f, -0.62f, 0f, false, 1f);

    private final Slot slot;
    private final Item example;
    /** Where the hand holds the vanilla model, in item model space (a sprite spans 0..1). */
    final float gripX;
    final float gripY;
    final float gripZ;
    /** True when the vanilla model is a sprite whose handle runs along its diagonal. */
    final boolean diagonal;
    /** Cosmetics are drawn this much smaller in first person, so big ones don't cover the view. */
    final float firstPersonScale;

    WeaponType(Slot slot, Item example, float gripX, float gripY, float gripZ, boolean diagonal, float firstPersonScale) {
        this.slot = slot;
        this.example = example;
        this.gripX = gripX;
        this.gripY = gripY;
        this.gripZ = gripZ;
        this.diagonal = diagonal;
        this.firstPersonScale = firstPersonScale;
    }

    public Slot slot() {
        return slot;
    }

    /** The item shown in the wardrobe preview. */
    Item example() {
        return example;
    }

    /** The type of this item, or null when it isn't one of these weapons. */
    public static WeaponType of(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        if (stack.isIn(ItemTags.SWORDS)) {
            return SWORD;
        }
        if (stack.isIn(ItemTags.AXES)) {
            return AXE;
        }
        if (stack.isOf(Items.MACE)) {
            return MACE;
        }
        return stack.isOf(Items.TRIDENT) ? TRIDENT : null;
    }

    /** The type drawn from this wardrobe slot, or null for slots worn on the body. */
    public static WeaponType of(Slot slot) {
        for (WeaponType t : values()) {
            if (t.slot == slot) {
                return t;
            }
        }
        return null;
    }

    /** The size slider of this type. */
    public NumberSetting sizeSetting() {
        return switch (this) {
            case SWORD -> Modules.COSMETICS.swordSize;
            case AXE -> Modules.COSMETICS.axeSize;
            case MACE -> Modules.COSMETICS.maceSize;
            case TRIDENT -> Modules.COSMETICS.tridentSize;
        };
    }

    /** How big you draw your own weapons of this type (1 while the Cosmetics module is off). */
    public float size() {
        return Modules.COSMETICS.isEnabled() ? sizeSetting().get().floatValue() : 1f;
    }
}
