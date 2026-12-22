package dev.voidvisuals.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A set of blocks with a color each, edited on its own page. The map is never changed in place, so other
 * threads may read it. Serialized as {"minecraft:diamond_ore": "#FF4AEDD9", ...}.
 */
public final class BlockListSetting extends Setting<Map<Block, Integer>> {
    /** Ores all look like stone on a map, so they get the color of what they drop. First match wins. */
    private static final Map<String, Integer> KNOWN = new LinkedHashMap<>();

    static {
        KNOWN.put("ancient_debris", 0xFFFF8A4C);
        KNOWN.put("spawner", 0xFFB45CFF);
        KNOWN.put("diamond_ore", 0xFF4AEDD9);
        KNOWN.put("emerald_ore", 0xFF17DD62);
        KNOWN.put("gold_ore", 0xFFFFD83D);
        KNOWN.put("redstone_ore", 0xFFFF2A2A);
        KNOWN.put("lapis_ore", 0xFF3C6CFF);
        KNOWN.put("iron_ore", 0xFFD8AF93);
        KNOWN.put("copper_ore", 0xFFE77C56);
        KNOWN.put("coal_ore", 0xFF7A7A85);
        KNOWN.put("quartz_ore", 0xFFF0E6DC);
    }

    public BlockListSetting(String name, String description, List<Block> defaults) {
        super(name, description, withStartingColors(defaults));
    }

    private static Map<Block, Integer> withStartingColors(List<Block> blocks) {
        Map<Block, Integer> map = new LinkedHashMap<>();
        for (Block b : blocks) {
            map.put(b, startingColor(b));
        }
        return Collections.unmodifiableMap(map);
    }

    /** The color a block gets when it is first switched on: by name for ores, else its map color. */
    public static int startingColor(Block block) {
        String path = Registries.BLOCK.getId(block).getPath();
        for (Map.Entry<String, Integer> e : KNOWN.entrySet()) {
            if (path.endsWith(e.getKey())) {
                return e.getValue();
            }
        }
        MapColor map = block.getDefaultMapColor();
        return map == MapColor.CLEAR ? 0xFFFFFFFF : map.color | 0xFF000000;
    }

    public boolean has(Block block) {
        return get().containsKey(block);
    }

    /** Adds the block or changes its color. */
    public void put(Block block, int color) {
        Map<Block, Integer> next = new LinkedHashMap<>(get());
        next.put(block, color);
        set(Collections.unmodifiableMap(next));
    }

    public void remove(Block block) {
        Map<Block, Integer> next = new LinkedHashMap<>(get());
        next.remove(block);
        set(Collections.unmodifiableMap(next));
    }

    @Override
    public JsonElement toJson() {
        JsonObject obj = new JsonObject();
        get().forEach((block, color) -> obj.addProperty(Registries.BLOCK.getId(block).toString(), ColorSetting.toHex(color)));
        return obj;
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json == null || !json.isJsonObject()) {
            return;
        }
        Map<Block, Integer> next = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
            Identifier id = Identifier.tryParse(e.getKey());
            // The registry answers air for ids it doesn't know (a removed mod's block, a typo).
            Block block = id == null ? Blocks.AIR : Registries.BLOCK.get(id);
            if (block == Blocks.AIR) {
                continue;
            }
            Integer color = e.getValue().isJsonPrimitive() ? ColorSetting.parseHex(e.getValue().getAsString()) : null;
            next.put(block, color == null ? startingColor(block) : color);
        }
        set(Collections.unmodifiableMap(next));
    }
}
