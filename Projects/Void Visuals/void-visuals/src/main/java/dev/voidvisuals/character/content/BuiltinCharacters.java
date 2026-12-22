package dev.voidvisuals.character.content;

import dev.voidvisuals.character.CharacterModel;
import java.util.List;

/** The characters that ship with the mod. */
public final class BuiltinCharacters {
    private BuiltinCharacters() {
    }

    public static void register(List<CharacterModel> out) {
        out.add(new Doom());
    }
}
