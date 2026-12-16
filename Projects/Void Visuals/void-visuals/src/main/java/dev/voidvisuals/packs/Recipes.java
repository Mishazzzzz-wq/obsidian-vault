package dev.voidvisuals.packs;

/** The tinter recipe for imported packs. */
public final class Recipes {
    private Recipes() {
    }

    /** Wraps a recipe so the tinter grade runs after it (or alone, when there is no recipe). */
    public static Recipe tinted(Recipe base, Grade tint, boolean anyTexture) {
        if (tint == null || tint.isIdentity()) {
            return base;
        }
        return new Recipe() {
            @Override
            public boolean handles(String ns, String path) {
                return (base != null && base.handles(ns, path))
                        || anyTexture && path.startsWith("textures/") && path.endsWith(".png") && !path.startsWith("textures/font/") && !isArmor(path);
            }

            @Override
            public Img apply(String path, Img img) {
                if (base != null && base.handles("minecraft", path)) {
                    img = base.apply(path, img);
                }
                return img.grade(tint);
            }

            @Override
            public String key() {
                return (base == null ? "" : base.key()) + "+tint:" + tint.key();
            }
        };
    }

    /** Worn armor and armor item icons: themes leave these vanilla. */
    static boolean isArmor(String p) {
        if (p.startsWith("textures/entity/equipment/") || p.startsWith("textures/trims/")) {
            return true;
        }
        if (!p.startsWith("textures/item/")) {
            return false;
        }
        String n = p.substring("textures/item/".length());
        return n.contains("_helmet") || n.contains("_chestplate") || n.contains("_leggings")
                || n.contains("_boots") || n.contains("horse_armor") || n.contains("wolf_armor");
    }
}
