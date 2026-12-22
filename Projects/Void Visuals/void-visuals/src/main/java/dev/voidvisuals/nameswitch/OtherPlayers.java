package dev.voidvisuals.nameswitch;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.voidvisuals.config.JsonFiles;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.scoreboard.Team;
import net.minecraft.text.Text;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Nameswitch for the other players: shows them with a skin and a name you choose, for everyone or for one
 * player. Only your screen changes; every other part of the mod keeps using the real names.
 */
public final class OtherPlayers {
    /** The player name of the look that goes for everyone. */
    public static final String EVERYONE = "";
    /** UUID version of players that server plugins make up, such as shop keepers. */
    private static final int NPC_UUID = 2;

    /** What to show for a player ({@link #EVERYONE} or a name). An empty skin or name keeps the real one. */
    public record Look(String player, String skin, String name) {
        public boolean everyone() {
            return player.isEmpty();
        }
    }

    private static final OtherPlayers INSTANCE = new OtherPlayers();

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("nameswitch-others.json");
    /** By player name. Everyone's look sorts first, because its key is empty. */
    private final Map<String, Look> looks = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private boolean enabled;

    private OtherPlayers() {
        load();
    }

    public static OtherPlayers get() {
        return INSTANCE;
    }

    public boolean enabled() {
        return enabled;
    }

    public void setEnabled(boolean on) {
        enabled = on;
        save();
    }

    public Collection<Look> looks() {
        return looks.values();
    }

    /** Adds the look, or replaces the one that player had. */
    public void put(Look look) {
        looks.put(look.player(), look);
        enabled = true;
        save();
    }

    public void remove(Look look) {
        looks.remove(look.player());
        save();
    }

    /** The skin to show for another player, or null to keep theirs. */
    public SkinTextures skinFor(GameProfile profile) {
        for (Look look : looksFor(profile)) {
            SkinTextures skin = look.skin().isEmpty() ? null : Nameswitch.get().savedSkin(look.skin());
            if (skin != null) {
                return skin;
            }
        }
        return null;
    }

    /** The name to show for another player in their team's colors, or null to keep theirs. */
    public Text nameFor(GameProfile profile, Team team) {
        for (Look look : looksFor(profile)) {
            if (!look.name().isEmpty()) {
                return Team.decorateName(team, Text.literal(look.name()));
            }
        }
        return null;
    }

    /** The looks that go for this player: their own first, then everyone's for what that leaves open. */
    private List<Look> looksFor(GameProfile profile) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!enabled || looks.isEmpty() || client.player == null || profile.id().equals(client.player.getUuid())) {
            return List.of();
        }
        List<Look> found = new ArrayList<>(2);
        Look own = looks.get(profile.name());
        if (own != null) {
            found.add(own);
        }
        Look everyone = looks.get(EVERYONE);
        if (everyone != null && everyone != own && profile.id().version() != NPC_UUID) {
            found.add(everyone);
        }
        return found;
    }

    private void save() {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", enabled);
        JsonArray list = new JsonArray();
        for (Look look : looks.values()) {
            JsonObject l = new JsonObject();
            l.addProperty("player", look.player());
            l.addProperty("skin", look.skin());
            l.addProperty("name", look.name());
            list.add(l);
        }
        o.add("looks", list);
        JsonFiles.write(file, o);
    }

    private void load() {
        JsonElement json = JsonFiles.read(file);
        if (json == null || !json.isJsonObject()) {
            return;
        }
        JsonObject o = json.getAsJsonObject();
        try {
            enabled = o.has("enabled") && o.get("enabled").getAsBoolean();
            if (o.has("looks")) {
                for (JsonElement e : o.getAsJsonArray("looks")) {
                    JsonObject l = e.getAsJsonObject();
                    Look look = new Look(l.get("player").getAsString(), l.get("skin").getAsString(), l.get("name").getAsString());
                    looks.put(look.player(), look);
                }
            }
        } catch (RuntimeException ex) {
            dev.voidvisuals.VoidVisuals.LOGGER.warn("Could not read {}: {}", file, ex.toString());
        }
    }
}
