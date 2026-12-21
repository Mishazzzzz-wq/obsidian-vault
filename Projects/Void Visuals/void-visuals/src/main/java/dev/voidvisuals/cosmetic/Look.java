package dev.voidvisuals.cosmetic;

import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterPrefs;

/**
 * What one player wears: the character drawn in place of the vanilla body (or none), and one
 * cosmetic per slot with its style. Your own look comes from the wardrobe; other players' looks come
 * from the cosmetics server (see {@code dev.voidvisuals.sync}).
 */
public interface Look {
    /** The character drawn instead of the vanilla body, or null for the normal skin. */
    CharacterModel character();

    CharacterPrefs characterPrefs(CharacterModel c);

    /** The cosmetic worn in this slot, or null. */
    Cosmetic equipped(Slot slot);

    Style style(Cosmetic c);

    /** True when there is anything to draw. */
    default boolean isEmpty() {
        if (character() != null) {
            return false;
        }
        for (Slot s : Slot.values()) {
            if (s.equippable() && equipped(s) != null) {
                return false;
            }
        }
        return true;
    }
}
