package dev.voidvisuals.ui;

import dev.voidvisuals.util.ColorUtil;

/** Colors and radii of the Void Visuals UI, in one place. */
public final class Theme {
    /** Panel background #0E0E11 at ~92% opacity. */
    public static final int PANEL = 0xEB0E0E11;
    /** 1px panel border, white at 6%. */
    public static final int PANEL_BORDER = 0x10FFFFFF;
    public static final int PANEL_SHADOW = 0x99000000;
    /** Disabled module card. */
    public static final int CARD = 0xFF17171B;
    public static final int CARD_HOVER = 0xFF1C1C21;
    /** Enabled module card: light surface with dark text. */
    public static final int CARD_ON = 0xFFEDEDF0;
    public static final int CARD_ON_HOVER = 0xFFFFFFFF;
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_DARK = 0xFF111114;
    /** Secondary text #8A8A93. */
    public static final int SUBTEXT = 0xFF8A8A93;
    public static final int SUBTEXT_DARK = 0xFF5C5C66;
    /** Row separators, white at 4%. */
    public static final int HAIRLINE = 0x0AFFFFFF;
    /** Pills, tracks and input backgrounds. */
    public static final int CONTROL = 0xFF1C1C22;
    public static final int CONTROL_HOVER = 0xFF24242B;
    public static final int CONTROL_ACTIVE = 0xFF2C2C34;
    public static final int CONTROL_BORDER = 0x12FFFFFF;
    public static final int TRACK_OFF = 0xFF2A2A31;
    public static final int DANGER = 0xFFFF5D5D;
    public static final int SUCCESS = 0xFF52D88A;

    public static final float PANEL_RADIUS = 14f;
    public static final float CARD_RADIUS = 10f;
    public static final float TILE_RADIUS = 12f;
    public static final float PILL_RADIUS = 100f;

    private Theme() {
    }

    /** The user's accent color, always opaque. */
    public static int accent() {
        return ColorUtil.themeAccent() | 0xFF000000;
    }

    /** End color of the accent gradient: the chosen gradient theme's second color, or a lighter accent. */
    public static int accentEnd() {
        int end = dev.voidvisuals.VoidVisuals.config() != null ? dev.voidvisuals.VoidVisuals.config().ui().accentEnd : 0;
        return end != 0 ? end | 0xFF000000 : ColorUtil.lerp(accent(), 0xFFFFFFFF, 0.35f);
    }

    /** Text color that stays readable on the accent color. */
    public static int onAccent() {
        return ColorUtil.luminance(accent()) > 0.6f ? TEXT_DARK : TEXT;
    }
}
