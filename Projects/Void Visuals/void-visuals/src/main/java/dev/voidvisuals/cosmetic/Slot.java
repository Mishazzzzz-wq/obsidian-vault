package dev.voidvisuals.cosmetic;

/**
 * Wardrobe slots: one cosmetic may be equipped per slot. Emotes are played, not equipped. Weapons
 * are drawn in place of the held item, not on the body (see {@link WeaponType}).
 */
public enum Slot {
    HATS("Hats"),
    CAPES("Capes"),
    WINGS("Wings"),
    BACK("Back"),
    AURAS("Auras"),
    HALOS("Halos"),
    PETS("Pets"),
    MASKS("Masks"),
    /** Swords. The name is from when only swords could be swapped; saves and the sync server use it. */
    WEAPONS("Swords"),
    AXES("Axes"),
    MACES("Maces"),
    TRIDENTS("Tridents"),
    EMOTES("Emotes");

    private final String label;

    Slot(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean equippable() {
        return this != EMOTES;
    }

    /** True for the slots that replace a held weapon. */
    public boolean isWeapon() {
        return WeaponType.of(this) != null;
    }
}
