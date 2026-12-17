package dev.voidvisuals.cosmetic;

import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterPrefs;
import dev.voidvisuals.character.Characters;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.UUID;
import java.util.function.Function;

/** Finds the {@link Look} of a rendered player: your own from the wardrobe, others from the sync cache. */
public final class Looks {
    /** Your own look: the active character, and the wardrobe while the Cosmetics module is on. */
    public static final Look LOCAL = new Look() {
        @Override
        public CharacterModel character() {
            return Characters.get().active();
        }

        @Override
        public CharacterPrefs characterPrefs(CharacterModel c) {
            return Characters.get().prefs(c);
        }

        @Override
        public Cosmetic equipped(Slot slot) {
            return Modules.COSMETICS.isEnabled() ? Wardrobe.get().equipped(slot) : null;
        }

        @Override
        public Style style(Cosmetic c) {
            return Wardrobe.get().style(c);
        }
    };

    /** Set by the sync client: looks of other players by UUID (null when unknown or offline). */
    private static Function<UUID, Look> remote = id -> null;

    private Looks() {
    }

    public static void setRemote(Function<UUID, Look> source) {
        remote = source == null ? id -> null : source;
    }

    /** The look of the entity with this id, or null when it has none. */
    public static Look of(int entityId) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player != null && entityId == client.player.getId()) {
            return LOCAL;
        }
        if (client.world == null) {
            return null;
        }
        Entity e = client.world.getEntityById(entityId);
        return e instanceof PlayerEntity p ? remote.apply(p.getUuid()) : null;
    }

    /** The character drawn in place of this entity's body, or null. */
    public static CharacterModel character(int entityId) {
        Look look = of(entityId);
        return look == null ? null : look.character();
    }
}
