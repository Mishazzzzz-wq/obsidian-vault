package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.ColorSetting;
import dev.voidvisuals.setting.ModeSetting;
import dev.voidvisuals.setting.NumberSetting;
import dev.voidvisuals.util.ColorUtil;

import java.util.List;

/**
 * Colored fill and outline on players. Depth-tested only: it re-draws the model where it is already
 * visible, so it never shows anyone through walls. There is deliberately no through-walls option.
 */
public final class Chams extends Module {
    public static final int KIND_NONE = 0;
    public static final int KIND_OTHER = 1;
    public static final int KIND_SELF = 2;
    /** A player Staff Alert flags: gets the staff outline, whether or not Chams is on. */
    public static final int KIND_STAFF = 3;
    private static final List<String> COLOR_MODES = List.of(ColorUtil.MODE_THEME, ColorUtil.MODE_CUSTOM, ColorUtil.MODE_RAINBOW);

    private final BooleanSetting others = addSetting(new BooleanSetting("Others", "Apply to other players", true));
    private final BooleanSetting self = addSetting(new BooleanSetting("Self", "Apply to yourself in third person", false));
    private final BooleanSetting hands = addSetting(new BooleanSetting("Hands", "Apply to your first-person arms", false));
    private final BooleanSetting fill = addSetting(new BooleanSetting("Fill", "Tint the visible model", true));
    private final ModeSetting fillMode = addSetting(new ModeSetting("Fill Mode", "Fill color source", ColorUtil.MODE_THEME, COLOR_MODES).visibleWhen(fill::get));
    private final ColorSetting fillColor = addSetting(new ColorSetting("Fill Color", "Fill color; alpha = strength", 0x598B7CFF).visibleWhen(fill::get));
    private final BooleanSetting outline = addSetting(new BooleanSetting("Outline", "Draw an outline around the visible model", true));
    private final ModeSetting outlineMode = addSetting(new ModeSetting("Outline Mode", "Outline color source", ColorUtil.MODE_CUSTOM, COLOR_MODES).visibleWhen(outline::get));
    private final ColorSetting outlineColor = addSetting(new ColorSetting("Outline Color", "Outline color", 0xFFFFFFFF).visibleWhen(outline::get));
    private final NumberSetting outlineWidth = addSetting(new NumberSetting("Outline Width", "Outline thickness", 0.02, 0.005, 0.08, 0.005).visibleWhen(outline::get));

    public Chams() {
        super("Chams", "Depth-tested fill and outline on players", Category.VISUALS);
    }

    public boolean appliesTo(int kind) {
        return isEnabled() && ((kind == KIND_OTHER && others.get()) || (kind == KIND_SELF && self.get()));
    }

    public boolean appliesToHands() {
        return isEnabled() && hands.get();
    }

    public boolean fill() {
        return fill.get();
    }

    public boolean outline() {
        return outline.get();
    }

    public int fillColor() {
        return ColorUtil.resolve(fillMode, fillColor, 0f);
    }

    public int outlineColor() {
        return ColorUtil.resolve(outlineMode, outlineColor, 0.15f);
    }

    /** Outline width in thousandths of a block, packed where the outline shader reads it. */
    public int outlineOverlay() {
        return Math.round(outlineWidth.get().floatValue() * 1000f) & 0xFFFF;
    }
}
