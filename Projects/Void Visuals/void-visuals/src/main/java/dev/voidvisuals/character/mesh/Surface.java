package dev.voidvisuals.character.mesh;

/** What a point on a {@link Mesh} is made of: picks its color and how it catches the light. */
public enum Surface {
    STEEL,
    CLOTH,
    /** The shaded inside of cloth. */
    LINING,
    GOLD,
    LEATHER,
    SKIN,
    /** Shiny and wet-looking: eyes. */
    EYE,
    /** Slits, gaps and joints that swallow the light. */
    DARK;

    static final Surface[] ALL = values();

    public static Surface of(int ordinal) {
        return ALL[ordinal];
    }
}
