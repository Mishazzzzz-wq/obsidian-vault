package dev.voidvisuals.cosmetic.content;

import dev.voidvisuals.cosmetic.Cosmetic;

import java.util.List;

/** Registers every built-in cosmetic. */
public final class AllContent {
    private AllContent() {
    }

    public static void register(List<Cosmetic> out) {
        Hats.register(out);
        Capes.register(out);
        Wings.register(out);
        BackItems.register(out);
        Auras.register(out);
        Halos.register(out);
        Pets.register(out);
        Masks.register(out);
        Weapons.register(out);
        Maces.register(out);
        Tridents.register(out);
    }
}
