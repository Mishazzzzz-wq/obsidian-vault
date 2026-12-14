package dev.voidvisuals.packs;

/** A built-in pack: an id, a name, a short description, its swatch and how it is generated. */
public record PackDef(String id, String name, String description, int[] swatch, Kind kind, Grade theme) {
    public enum Kind { THEME, WEAPONS, SPEARMACE }

    public String packId() {
        return "voidvisuals/" + id;
    }
}
