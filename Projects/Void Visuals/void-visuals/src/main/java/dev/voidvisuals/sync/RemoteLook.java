package dev.voidvisuals.sync;

import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterPrefs;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.Look;
import dev.voidvisuals.cosmetic.Slot;
import dev.voidvisuals.cosmetic.Style;

import java.util.EnumMap;
import java.util.Map;

/** Another player's look as the cosmetics server sent it, already checked by {@link LookCodec}. */
final class RemoteLook implements Look {
    private final CharacterModel character;
    private final CharacterPrefs prefs;
    private final EnumMap<Slot, Cosmetic> equipped;
    private final Map<String, Style> styles;

    RemoteLook(CharacterModel character, CharacterPrefs prefs, EnumMap<Slot, Cosmetic> equipped, Map<String, Style> styles) {
        this.character = character;
        this.prefs = prefs;
        this.equipped = equipped;
        this.styles = styles;
    }

    @Override
    public CharacterModel character() {
        return character;
    }

    @Override
    public CharacterPrefs characterPrefs(CharacterModel c) {
        return prefs;
    }

    @Override
    public Cosmetic equipped(Slot slot) {
        return equipped.get(slot);
    }

    @Override
    public Style style(Cosmetic c) {
        Style s = styles.get(c.id());
        return s != null ? s : c.defaults();
    }
}
