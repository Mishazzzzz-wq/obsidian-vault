package dev.voidvisuals.module;

public enum Category {
    VISUALS("Visuals"),
    PVP("PvP"),
    UTILITY("Utility");

    private final String displayName;

    Category(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
