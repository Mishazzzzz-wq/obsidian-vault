package dev.voidvisuals.character;

import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Style;

/** A player-model replacement: either built in (drawn from code) or imported from a file. */
public abstract class CharacterModel {
    private final String id;
    private final String name;
    private final String description;
    private final Style defaults;

    protected CharacterModel(String id, String name, String description, Style defaults) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.defaults = defaults;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public Style defaults() {
        return defaults;
    }

    public boolean imported() {
        return false;
    }

    /** Draws the whole character in pose space with its feet at the origin, facing +Z. */
    public abstract void draw(Brush b, Rig rig, CharacterPrefs prefs);

    /**
     * Draws one part in its own local space (pivot at the origin, rest orientation), for the
     * first-person arm. Returns false when the character has nothing for that part.
     */
    public abstract boolean drawPart(Brush b, Part part, CharacterPrefs prefs);
}
