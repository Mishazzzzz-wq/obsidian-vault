package dev.voidvisuals.module;

public enum Category {
    VISUALS("Visuals"),
    PVP("PvP"),
    /** Shown on the Packs page rather than a module list. */
    PACKS("Packs");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
