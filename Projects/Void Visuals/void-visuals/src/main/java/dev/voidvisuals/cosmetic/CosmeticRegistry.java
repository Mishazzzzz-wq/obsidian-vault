package dev.voidvisuals.cosmetic;

import dev.voidvisuals.cosmetic.content.AllContent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Every cosmetic, by id and by slot. Built once on first use. */
public final class CosmeticRegistry {
    private static Map<String, Cosmetic> byId;
    private static Map<Slot, List<Cosmetic>> bySlot;

    private CosmeticRegistry() {
    }

    private static void ensure() {
        if (byId != null) {
            return;
        }
        List<Cosmetic> all = new ArrayList<>();
        AllContent.register(all);
        Map<String, Cosmetic> ids = new HashMap<>();
        Map<Slot, List<Cosmetic>> slots = new EnumMap<>(Slot.class);
        for (Slot s : Slot.values()) {
            slots.put(s, new ArrayList<>());
        }
        for (Cosmetic c : all) {
            ids.put(c.id(), c);
            slots.get(c.slot()).add(c);
        }
        byId = ids;
        bySlot = slots;
    }

    public static Cosmetic byId(String id) {
        ensure();
        return byId.get(id);
    }

    public static List<Cosmetic> inSlot(Slot slot) {
        ensure();
        return Collections.unmodifiableList(bySlot.get(slot));
    }
}
