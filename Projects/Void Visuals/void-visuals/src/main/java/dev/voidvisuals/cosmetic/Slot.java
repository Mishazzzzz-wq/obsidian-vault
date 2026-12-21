package dev.voidvisuals.cosmetic;

/**
 * Wardrobe slots: one cosmetic may be equipped per slot. Emotes are played, not equipped. Weapons
 * are drawn in place of a held sword, not on the body.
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
    WEAPONS("Weapons"),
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
}
