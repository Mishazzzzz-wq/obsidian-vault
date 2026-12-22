package dev.voidvisuals.sync;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.character.BuiltinCharacter;
import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterPrefs;
import dev.voidvisuals.character.Characters;
import dev.voidvisuals.cosmetic.Cosmetic;
import dev.voidvisuals.cosmetic.CosmeticRegistry;
import dev.voidvisuals.cosmetic.Look;
import dev.voidvisuals.cosmetic.Looks;
import dev.voidvisuals.cosmetic.Slot;
import dev.voidvisuals.cosmetic.Style;
import dev.voidvisuals.cosmetic.WeaponType;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * The look as it travels to and from the cosmetics server: ids of built-in characters and
 * cosmetics, and their style numbers. Nothing else about the player is in it.
 *
 * <pre>{"v":1, "character":"void_knight", "characterPrefs":{...}, "equipped":{"HATS":"top_hat"}, "styles":{"top_hat":{...}}}</pre>
 *
 * Decoding trusts nothing: unknown ids are dropped, a cosmetic must fit its slot, and every style
 * number is clamped by {@link Style#fromJson}. Imported characters stay local (their model files are
 * on your computer), so only built-in characters are shared.
 */
public final class LookCodec {
    static final int VERSION = 1;

    private LookCodec() {
    }

    /** Your current look, as sent to the server. */
    public static JsonObject encodeLocal() {
        Look look = Looks.LOCAL;
        JsonObject o = new JsonObject();
        o.addProperty("v", VERSION);
        CharacterModel c = look.character();
        if (c instanceof BuiltinCharacter) {
            o.addProperty("character", c.id());
            o.add("characterPrefs", look.characterPrefs(c).toJson());
        }
        JsonObject eq = new JsonObject();
        JsonObject styles = new JsonObject();
        for (Slot slot : Slot.values()) {
            Cosmetic worn = slot.equippable() ? look.equipped(slot) : null;
            if (worn != null) {
                eq.addProperty(slot.name(), worn.id());
                Style style = look.style(worn);
                WeaponType weapon = WeaponType.of(slot);
                if (weapon != null) {
                    // Others get the size you see: the type's slider times the cosmetic's own scale.
                    style = style.copy();
                    style.scale *= weapon.size();
                }
                styles.add(worn.id(), style.toJson());
            }
        }
        o.add("equipped", eq);
        o.add("styles", styles);
        return o;
    }

    /** Another player's look, or null when it holds nothing this version can draw. Main thread. */
    static RemoteLook decode(JsonObject o) {
        if (o == null) {
            return null;
        }
        CharacterModel character = null;
        CharacterPrefs prefs = null;
        String charId = string(o.get("character"));
        if (charId != null) {
            CharacterModel c = Characters.get().byId(charId);
            if (c instanceof BuiltinCharacter) {
                character = c;
                JsonElement p = o.get("characterPrefs");
                prefs = p != null && p.isJsonObject() ? safePrefs(p.getAsJsonObject(), c) : new CharacterPrefs(c.defaults().copy());
            }
        }
        EnumMap<Slot, Cosmetic> equipped = new EnumMap<>(Slot.class);
        Map<String, Style> styles = new HashMap<>();
        JsonElement eq = o.get("equipped");
        JsonElement st = o.get("styles");
        JsonObject styleObj = st != null && st.isJsonObject() ? st.getAsJsonObject() : new JsonObject();
        if (eq != null && eq.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : eq.getAsJsonObject().entrySet()) {
                Slot slot = slot(e.getKey());
                Cosmetic c = CosmeticRegistry.byId(string(e.getValue()));
                if (slot == null || !slot.equippable() || c == null || c.slot() != slot) {
                    continue;
                }
                equipped.put(slot, c);
                JsonElement s = styleObj.get(c.id());
                styles.put(c.id(), s != null && s.isJsonObject() ? Style.fromJson(s.getAsJsonObject(), c.defaults()) : c.defaults().copy());
            }
        }
        if (character == null && equipped.isEmpty()) {
            return null;
        }
        return new RemoteLook(character, prefs, equipped, styles);
    }

    private static CharacterPrefs safePrefs(JsonObject o, CharacterModel c) {
        try {
            return CharacterPrefs.fromJson(o, c.defaults());
        } catch (RuntimeException e) {
            return new CharacterPrefs(c.defaults().copy());
        }
    }

    private static Slot slot(String name) {
        try {
            return Slot.valueOf(name);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String string(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : null;
    }
}
