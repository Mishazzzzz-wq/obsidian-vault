package dev.voidvisuals.character;

import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.Style;
import java.util.EnumMap;
import java.util.Map;

/**
 * A character drawn from code: one drawer per vanilla part, each working in the part's local
 * space (pivot at the origin; the head and body extend up, arms and legs hang down).
 */
public final class BuiltinCharacter extends CharacterModel {
    @FunctionalInterface
    public interface PartDrawer {
        void draw(Brush b, float time);
    }

    private final Map<Part, PartDrawer> parts = new EnumMap<>(Part.class);

    public BuiltinCharacter(String id, String name, String description, Style defaults) {
        super(id, name, description, defaults);
    }

    public BuiltinCharacter part(Part part, PartDrawer drawer) {
        parts.put(part, drawer);
        return this;
    }

    @Override
    public void draw(Brush b, Rig rig, CharacterPrefs prefs) {
        float t = b.time();
        for (Part p : Part.RIGGED) {
            PartDrawer d = parts.get(p);
            if (d == null) {
                continue;
            }
            b.push();
            rig.apply(b, p);
            d.draw(b, t);
            b.pop();
        }
    }

    @Override
    public boolean drawPart(Brush b, Part part, CharacterPrefs prefs) {
        PartDrawer d = parts.get(part);
        if (d == null) {
            return false;
        }
        d.draw(b, b.time());
        return true;
    }
}
