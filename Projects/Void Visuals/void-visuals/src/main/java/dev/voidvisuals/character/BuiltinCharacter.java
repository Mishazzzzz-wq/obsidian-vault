package dev.voidvisuals.character;

import dev.voidvisuals.cosmetic.Style;

/**
 * A character that ships with the mod. Everyone with the mod has it, so its id can be shared
 * through the cosmetics server (imported ones can't).
 */
public abstract class BuiltinCharacter extends CharacterModel {
    protected BuiltinCharacter(String id, String name, String description, Style defaults) {
        super(id, name, description, defaults);
    }
}
