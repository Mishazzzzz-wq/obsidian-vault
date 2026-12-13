package dev.voidvisuals.module.impl.pvp;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.Setting;
import dev.voidvisuals.setting.TextSetting;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One-click PvP preset for diamond SMP play. Turning it on snapshots every setting it is about to
 * touch, then applies the preset; turning it off restores the snapshot exactly. The "Changes" row
 * lists what it does before you enable it.
 */
public final class DiamondSmpPack extends Module {
    private record Change(String module, Map<String, JsonElement> values, String summary) {
    }

    private static final List<Change> CHANGES = List.of(
            change("Low Fire", "Low Fire on: lowered 0.3, 50% opacity", "Height", 0.3, "Opacity", 0.5),
            change("Low Shield", "Low Shield on: shield lowered 0.15", "Shield Height", 0.15),
            change("Clear View", "Clear View on: clear water and lava", "Clear Water", true, "Clear Lava", true),
            change("Hit Color", "Hit Color on: tinted hurt flash and sparks", "Hit Particles", true),
            change("Totem Pop Visuals", "Totem Pop Visuals on: small totem and pop counter", "Small Totem", true, "Pop Counter", true),
            change("Crystal Visuals", "Crystal Visuals on: 25% blast particles", "Explosion Particles", 25.0),
            change("Cart Visuals", "Cart Visuals on: outline, fuse timer, 25% smoke", "Smoke", 25.0),
            change("Custom Crosshair", "Custom Crosshair on: Plus Dot with hit marker", "Style", "Plus Dot", "Hit Indicator", true),
            change("Damage Tint", "Damage Tint on: hurt flash and low HP vignette", "Hurt Flash", true, "Low HP Vignette", true));

    private final ActionSetting preview = addSetting(new ActionSetting("Changes", "What enabling this pack does",
            CHANGES.stream().map(Change::summary).toList(), "Show", this::showChange));
    private final ActionSetting undo = addSetting(new ActionSetting("Undo", "Restore everything this pack changed", "Undo",
            () -> setEnabled(false)));
    /** JSON snapshot of the touched modules before the pack was applied; empty when not applied. */
    private final TextSetting snapshot = addSetting(new TextSetting("Snapshot", "Saved state for undo", "", 1 << 16)
            .visibleWhen(() -> false));

    public DiamondSmpPack() {
        super("Diamond SMP Pack", "One-click PvP preset; turn off to undo", Category.PVP);
    }

    private static Change change(String module, String summary, Object... pairs) {
        Map<String, JsonElement> values = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            Object v = pairs[i + 1];
            JsonElement json = v instanceof Boolean b ? new JsonPrimitive(b)
                    : v instanceof Number n ? new JsonPrimitive(n)
                    : new JsonPrimitive(String.valueOf(v));
            values.put((String) pairs[i], json);
        }
        return new Change(module, values, summary);
    }

    private void showChange(int index) {
        Notifications.push(CHANGES.get(index).summary());
    }

    private static Module module(String name) {
        return VoidVisuals.modules() == null ? null : VoidVisuals.modules().byName(name).orElse(null);
    }

    private static Setting<?> setting(Module module, String name) {
        for (Setting<?> s : module.settings()) {
            if (s.name().equalsIgnoreCase(name)) {
                return s;
            }
        }
        return null;
    }

    @Override
    protected void onEnable() {
        if (!snapshot.get().isEmpty()) {
            // Already applied (restored from a saved config together with its snapshot).
            return;
        }
        JsonObject snap = new JsonObject();
        for (Change change : CHANGES) {
            Module m = module(change.module());
            if (m == null) {
                continue;
            }
            JsonObject entry = new JsonObject();
            entry.addProperty("enabled", m.isEnabled());
            JsonObject values = new JsonObject();
            for (String key : change.values().keySet()) {
                Setting<?> s = setting(m, key);
                if (s != null) {
                    values.add(s.name(), s.toJson());
                }
            }
            entry.add("settings", values);
            snap.add(m.name(), entry);
        }
        snapshot.set(snap.toString());
        int applied = 0;
        for (Change change : CHANGES) {
            Module m = module(change.module());
            if (m == null) {
                continue;
            }
            for (Map.Entry<String, JsonElement> value : change.values().entrySet()) {
                Setting<?> s = setting(m, value.getKey());
                if (s != null) {
                    s.fromJson(value.getValue());
                }
            }
            m.setEnabled(true);
            applied++;
        }
        Notifications.push("Diamond SMP Pack applied: " + applied + " modules. Turn it off to undo.");
    }

    @Override
    protected void onDisable() {
        String json = snapshot.get();
        if (json.isEmpty()) {
            return;
        }
        try {
            JsonObject snap = JsonParser.parseString(json).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : snap.entrySet()) {
                Module m = module(entry.getKey());
                if (m == null || !entry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject data = entry.getValue().getAsJsonObject();
                if (data.has("settings") && data.get("settings").isJsonObject()) {
                    for (Map.Entry<String, JsonElement> value : data.getAsJsonObject("settings").entrySet()) {
                        Setting<?> s = setting(m, value.getKey());
                        if (s != null) {
                            s.fromJson(value.getValue());
                        }
                    }
                }
                if (data.has("enabled")) {
                    m.setEnabled(data.get("enabled").getAsBoolean());
                }
            }
            Notifications.push("Diamond SMP Pack undone.");
        } catch (RuntimeException e) {
            VoidVisuals.LOGGER.warn("Diamond SMP Pack snapshot was unreadable; nothing restored", e);
        }
        snapshot.set("");
    }
}
