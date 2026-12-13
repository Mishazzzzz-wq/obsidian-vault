package dev.voidvisuals.cosmetic;

/** How a cosmetic's surfaces are colored. See {@link Paint}. */
public enum Material {
    SOLID("Solid"),
    METALLIC("Metallic"),
    GLASS("Glass"),
    GLOW("Glow"),
    GRADIENT("Gradient"),
    RAINBOW("Rainbow"),
    GALAXY("Galaxy"),
    HOLOGRAPHIC("Holo"),
    OUTLINE("Outline");

    private final String label;

    Material(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Materials drawn with additive blending (they light up instead of covering). */
    public boolean additive() {
        return this == GLOW || this == HOLOGRAPHIC;
    }
}
