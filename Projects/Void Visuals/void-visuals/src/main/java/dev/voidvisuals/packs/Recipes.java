package dev.voidvisuals.packs;

import java.util.Map;

/** The recipes behind the built-in packs and the tinter. */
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

    /** A colored theme over weapons, particles, glint and the hotbar (optionally blocks), with PvP tweaks. Armor stays vanilla. */
    public static Recipe theme(String id, Grade grade, boolean tweaks, boolean blocks) {
        return new Recipe() {
            @Override
            public boolean handles(String ns, String p) {
                if (!"minecraft".equals(ns) || !p.endsWith(".png")) {
                    return false;
                }
                if (isArmor(p)) {
                    return false;
                }
                return p.startsWith("textures/item/")
                        || p.startsWith("textures/particle/") || p.startsWith("textures/misc/enchanted_glint")
                        || p.startsWith("textures/gui/sprites/hud/hotbar") || p.startsWith("textures/entity/end_crystal/")
                        || p.startsWith("textures/entity/shield") || p.startsWith("textures/entity/projectiles/wind_charge")
                        || blocks && p.startsWith("textures/block/");
            }

            @Override
            public Img apply(String p, Img img) {
                img.grade(grade);
                if (tweaks) {
                    pvpTweaks(p, img);
                }
                return img;
            }

            @Override
            public String key() {
                return id + ":" + grade.key() + ":" + tweaks + ":" + blocks;
            }
        };
    }

    /**
     * PvP tweaks done with textures: glass hotbar, shorter swords, smaller and cleaner hit
     * particles, and a smaller totem.
     */
    static void pvpTweaks(String p, Img img) {
        if (p.equals("textures/gui/sprites/hud/hotbar.png")) {
            img.glass(0.45f, 0xFFFFFFFF, 0.2f);
        } else if (BuiltinPacks.isSword(p)) {
            img.shrink(0.8f, 0f, 1f);
        } else if (p.equals("textures/particle/critical_hit.png") || p.equals("textures/particle/enchanted_hit.png")) {
            img.shrink(0.65f, 0.5f, 0.5f);
        } else if (BuiltinPacks.isTotem(p)) {
            img.shrink(0.75f, 0.5f, 0.5f);
        }
    }

    /** Weapon recolors: each weapon type gets a gradient map toward its color; brown handles stay. */
    public static Recipe weapons(Map<String, Integer> colors, float strength) {
        return new Recipe() {
            @Override
            public boolean handles(String ns, String p) {
                return "minecraft".equals(ns) && type(p) != null;
            }

            private String type(String p) {
                if (BuiltinPacks.isSword(p)) return "sword";
                if (BuiltinPacks.isAxe(p)) return "axe";
                if (BuiltinPacks.isMace(p)) return "mace";
                if (BuiltinPacks.isSpear(p)) return "spear";
                if (BuiltinPacks.isTotem(p)) return "totem";
                if (BuiltinPacks.isShield(p)) return "shield";
                if (BuiltinPacks.isCrystal(p)) return "crystal";
                return null;
            }

            @Override
            public Img apply(String p, Img img) {
                Integer color = colors.get(type(p));
                if (color == null) {
                    return img;
                }
                Grade g = new Grade().map(Grade.lerpRgb(color, 0xFF000000, 0.8f), color, Grade.lerpRgb(color, 0xFFFFFFFF, 0.75f), strength);
                for (int i = 0; i < img.px.length; i++) {
                    int c = img.px[i];
                    if ((c >>> 24) != 0 && !isHandle(c)) {
                        img.px[i] = g.apply(c);
                    }
                }
                return img;
            }

            @Override
            public String key() {
                return "weapons:" + colors + ":" + strength;
            }
        };
    }

    /** Brown, fairly dark pixels: sticks and handles keep their color. */
    private static boolean isHandle(int c) {
        int r = (c >> 16) & 0xFF;
        int g = (c >> 8) & 0xFF;
        int b = c & 0xFF;
        return r > g && g > b && r - b > 30 && r < 170 && g < 130;
    }

    /** SpearMace: outlined weapon silhouettes and brighter wind-charge, gust and sweep particles. */
    public static Recipe spearMace() {
        return new Recipe() {
            @Override
            public boolean handles(String ns, String p) {
                if (!"minecraft".equals(ns)) {
                    return false;
                }
                return BuiltinPacks.isSpear(p) || BuiltinPacks.isMace(p) || BuiltinPacks.isSword(p) || BuiltinPacks.isAxe(p)
                        || p.equals("textures/item/wind_charge.png")
                        || p.startsWith("textures/particle/gust_") || p.startsWith("textures/particle/small_gust_")
                        || p.startsWith("textures/particle/sweep_") || p.startsWith("textures/entity/projectiles/wind_charge");
            }

            @Override
            public Img apply(String p, Img img) {
                if (p.startsWith("textures/particle/") || p.startsWith("textures/entity/projectiles/")) {
                    Grade g = new Grade().map(0xFF3A6E9E, 0xFF8FF3FF, 0xFFFFFFFF, 0.85f);
                    g.brightness = 1.15f;
                    return img.grade(g).boostAlpha(1.7f);
                }
                return img.outline(0xFF0E0E16);
            }

            @Override
            public String key() {
                return "spearmace:1";
            }
        };
    }
}
