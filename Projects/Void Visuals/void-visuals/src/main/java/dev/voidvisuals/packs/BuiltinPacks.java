package dev.voidvisuals.packs;

import java.util.List;
import java.util.Locale;

/**
 * The packs Void Visuals generates at load time by reprocessing vanilla textures. No art from
 * other creators is shipped: every texture comes from the game's own files, recolored here.
 */
public final class BuiltinPacks {
    public static final List<PackDef> ALL = List.of(
            theme("neon_pop", "Neon Pop", "Super-saturated, colorful PvP look", 0xFFFF2BD6, 0xFF00F0FF, 0xFFFFE600,
                    sat(2.3f, 1.15f, 1.06f)),
            theme("monochrome", "Monochrome", "Black-and-white, pale and clean", 0xFF111111, 0xFF808080, 0xFFF5F5F5,
                    mono()),
            theme("pastel", "Pastel", "Soft, light colors", 0xFFFFB3D9, 0xFFB3E5FF, 0xFFFFF3B3,
                    pastel()),
            theme("void", "Void", "Dark purple and black", 0xFF0B0614, 0xFF6A2CFF, 0xFFE6D9FF,
                    new Grade().map(0xFF0B0614, 0xFF6A2CFF, 0xFFE6D9FF, 0.78f)),
            theme("ice", "Ice", "Cold blue and white", 0xFF0D2A4A, 0xFF59C8FF, 0xFFF2FBFF,
                    new Grade().map(0xFF0D2A4A, 0xFF59C8FF, 0xFFF2FBFF, 0.75f)),
            theme("inferno", "Inferno", "Red, orange and gold", 0xFF2A0500, 0xFFFF4A12, 0xFFFFD86B,
                    new Grade().map(0xFF2A0500, 0xFFFF4A12, 0xFFFFD86B, 0.8f)),
            new PackDef("weapons", "Weapon Colors", "Custom colors for sword, axe, mace, spear, totem, shield and crystal",
                    new int[]{0xFF4FE3FF, 0xFFFF5C8A, 0xFFFFD84F}, PackDef.Kind.WEAPONS, null),
            new PackDef("spearmace", "SpearMace", "Outlined weapons and bright wind-charge and sweep particles",
                    new int[]{0xFF101018, 0xFFE8F6FF, 0xFF7CF1FF}, PackDef.Kind.SPEARMACE, null));

    private BuiltinPacks() {
    }

    private static PackDef theme(String id, String name, String desc, int a, int b, int c, Grade g) {
        return new PackDef(id, name, desc, new int[]{a, b, c}, PackDef.Kind.THEME, g);
    }

    private static Grade sat(float s, float contrast, float brightness) {
        Grade g = new Grade();
        g.saturation = s;
        g.contrast = contrast;
        g.brightness = brightness;
        return g;
    }

    private static Grade mono() {
        Grade g = new Grade();
        g.saturation = 0f;
        g.contrast = 1.2f;
        g.pale = 0.12f;
        return g;
    }

    private static Grade pastel() {
        Grade g = new Grade();
        g.saturation = 0.75f;
        g.pale = 0.35f;
        return g;
    }

    public static PackDef byPackId(String packId) {
        for (PackDef d : ALL) {
            if (d.packId().equals(packId)) {
                return d;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ path helpers

    static String file(String path) {
        int slash = path.lastIndexOf('/');
        return path.substring(slash + 1).toLowerCase(Locale.ROOT);
    }

    static boolean isSword(String path) {
        return path.startsWith("textures/item/") && file(path).endsWith("_sword.png");
    }

    static boolean isAxe(String path) {
        return path.startsWith("textures/item/") && file(path).endsWith("_axe.png");
    }

    static boolean isSpear(String path) {
        String f = file(path);
        return path.startsWith("textures/item/") && (f.endsWith("_spear.png") || f.endsWith("_spear_in_hand.png"));
    }

    static boolean isMace(String path) {
        return path.equals("textures/item/mace.png");
    }

    static boolean isTotem(String path) {
        return path.equals("textures/item/totem_of_undying.png");
    }

    static boolean isShield(String path) {
        return path.startsWith("textures/entity/shield_base");
    }

    static boolean isCrystal(String path) {
        return path.equals("textures/item/end_crystal.png") || path.startsWith("textures/entity/end_crystal/");
    }
}
