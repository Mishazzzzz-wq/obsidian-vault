package dev.voidvisuals.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.voidvisuals.config.JsonFiles;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What you wear: one cosmetic per slot, a style per cosmetic, and named outfits.
 * Saved to config/voidvisuals/cosmetics.json shortly after each change.
 */
public final class Wardrobe {
    public record Outfit(String name, Map<Slot, String> equipped, Map<String, Style> styles) {
    }

    private static final Wardrobe INSTANCE = new Wardrobe();

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("voidvisuals").resolve("cosmetics.json");
    private final Map<Slot, String> equipped = new EnumMap<>(Slot.class);
    private final Map<String, Style> styles = new HashMap<>();
    private final List<Outfit> outfits = new ArrayList<>();
    private long dirtySince = -1L;
    private boolean loaded;

    public static Wardrobe get() {
        INSTANCE.ensureLoaded();
        return INSTANCE;
    }

    public Cosmetic equipped(Slot slot) {
        String id = equipped.get(slot);
        return id == null ? null : CosmeticRegistry.byId(id);
    }

    public boolean isEquipped(Cosmetic c) {
        return c.id().equals(equipped.get(c.slot()));
    }

    /** Equips the cosmetic, or takes it off when it is already worn. */
    public void toggle(Cosmetic c) {
        if (isEquipped(c)) {
            equipped.remove(c.slot());
        } else {
            equipped.put(c.slot(), c.id());
        }
        markDirty();
    }

    public void unequip(Slot slot) {
        if (equipped.remove(slot) != null) {
            markDirty();
        }
    }

    public Style style(Cosmetic c) {
        return styles.computeIfAbsent(c.id(), id -> c.defaults().copy());
    }

    public void resetStyle(Cosmetic c) {
        styles.put(c.id(), c.defaults().copy());
        markDirty();
    }

    public List<Outfit> outfits() {
        return outfits;
    }

    public void saveOutfit(String name) {
        Map<String, Style> snap = new HashMap<>();
        for (String id : equipped.values()) {
            Cosmetic c = CosmeticRegistry.byId(id);
            if (c != null) {
                snap.put(id, style(c).copy());
            }
        }
        outfits.removeIf(o -> o.name().equalsIgnoreCase(name));
        outfits.add(new Outfit(name, new EnumMap<>(equipped), snap));
        markDirty();
    }

    public void wearOutfit(Outfit outfit) {
        equipped.clear();
        equipped.putAll(outfit.equipped());
        outfit.styles().forEach((id, s) -> styles.put(id, s.copy()));
        markDirty();
    }

    public void deleteOutfit(Outfit outfit) {
        outfits.remove(outfit);
        markDirty();
    }

    public void markDirty() {
        if (dirtySince < 0) {
            dirtySince = System.currentTimeMillis();
        }
    }

    /** Called every client tick; writes the file a second after the last change. */
    public void tick() {
        if (dirtySince >= 0 && System.currentTimeMillis() - dirtySince > 1000L) {
            save();
        }
    }

    public void save() {
        dirtySince = -1L;
        JsonObject root = new JsonObject();
        JsonObject eq = new JsonObject();
        equipped.forEach((slot, id) -> eq.addProperty(slot.name(), id));
        root.add("equipped", eq);
        JsonObject st = new JsonObject();
        styles.forEach((id, s) -> st.add(id, s.toJson()));
        root.add("styles", st);
        JsonArray out = new JsonArray();
        for (Outfit o : outfits) {
            JsonObject obj = new JsonObject();
            obj.addProperty("name", o.name());
            JsonObject oe = new JsonObject();
            o.equipped().forEach((slot, id) -> oe.addProperty(slot.name(), id));
            obj.add("equipped", oe);
            JsonObject os = new JsonObject();
            o.styles().forEach((id, s) -> os.add(id, s.toJson()));
            obj.add("styles", os);
            out.add(obj);
        }
        root.add("outfits", out);
        JsonFiles.write(file, root);
    }

    private void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        JsonElement json = JsonFiles.read(file);
        if (json == null || !json.isJsonObject()) {
            return;
        }
        JsonObject root = json.getAsJsonObject();
        readEquipped(root.getAsJsonObject("equipped"), equipped);
        readStyles(root.getAsJsonObject("styles"), styles);
        if (root.has("outfits") && root.get("outfits").isJsonArray()) {
            for (JsonElement e : root.getAsJsonArray("outfits")) {
                if (!e.isJsonObject()) {
                    continue;
                }
                JsonObject o = e.getAsJsonObject();
                Map<Slot, String> eq = new EnumMap<>(Slot.class);
                Map<String, Style> st = new HashMap<>();
                readEquipped(o.getAsJsonObject("equipped"), eq);
                readStyles(o.getAsJsonObject("styles"), st);
                outfits.add(new Outfit(o.has("name") ? o.get("name").getAsString() : "Outfit", eq, st));
            }
        }
    }

    private static void readEquipped(JsonObject obj, Map<Slot, String> into) {
        if (obj == null) {
            return;
        }
        for (Slot slot : Slot.values()) {
            if (!obj.has(slot.name())) {
                continue;
            }
            String id = obj.get(slot.name()).getAsString();
            if (slot == Slot.HALOS && id.equals("halo_crown")) {
                // v2 gave the Light Crown halo the same id as the Halo Crown hat.
                id = "halo_light_crown";
            }
            Cosmetic c = CosmeticRegistry.byId(id);
            if (c != null && c.slot() == slot) {
                into.put(slot, id);
            }
        }
    }

    private static void readStyles(JsonObject obj, Map<String, Style> into) {
        if (obj == null) {
            return;
        }
        for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
            Cosmetic c = CosmeticRegistry.byId(e.getKey());
            if (c != null && e.getValue().isJsonObject()) {
                into.put(e.getKey(), Style.fromJson(e.getValue().getAsJsonObject(), c.defaults()));
            }
        }
    }
}
