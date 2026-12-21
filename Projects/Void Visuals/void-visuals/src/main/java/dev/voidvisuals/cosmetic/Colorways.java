package dev.voidvisuals.cosmetic;

import java.util.List;

/** Named preset colorways that can be applied to any cosmetic. */
public final class Colorways {
    public record Colorway(String name, Material material, int primary, int secondary, int accent) {
        public void applyTo(Style s) {
            s.colors(material, primary, secondary, accent);
        }
    }

    public static final List<Colorway> ALL = List.of(
            new Colorway("Void Purple", Material.GRADIENT, 0xFF8B7CFF, 0xFF2A1B6B, 0xFFE9E4FF),
            new Colorway("Ice", Material.GLASS, 0xFFBFEFFF, 0xFF5FB8FF, 0xFFFFFFFF),
            new Colorway("Blood", Material.METALLIC, 0xFFC0182B, 0xFF4A0610, 0xFFFF8A8A),
            new Colorway("Gold", Material.METALLIC, 0xFFFFC53D, 0xFF9A6400, 0xFFFFF4C2),
            new Colorway("Mono", Material.SOLID, 0xFFEDEDF0, 0xFF2A2A31, 0xFF8A8A93),
            new Colorway("Toxic", Material.GLOW, 0xFF7CFF4F, 0xFF1C7A00, 0xFFE6FF5C),
            new Colorway("Galaxy", Material.GALAXY, 0xFF6B4CFF, 0xFF0B0620, 0xFFFFFFFF),
            new Colorway("Hologram", Material.HOLOGRAPHIC, 0xFF4FE3FF, 0xFF7A5CFF, 0xFFFFFFFF),
            new Colorway("Chroma", Material.RAINBOW, 0xFFFF4F7A, 0xFF4FA3FF, 0xFFFFFFFF));

    private Colorways() {
    }
}
