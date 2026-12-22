package dev.voidvisuals.ui;

import dev.voidvisuals.config.UiSettings;
import dev.voidvisuals.util.ColorUtil;

/** Colors and radii of the Dune Client UI, in one place. */
public final class Theme {
    /** Panel background, a warm near-black #14110B at ~92% opacity. */
    public static final int PANEL = 0xEB14110B;
    /** 1px panel border, sand at 9%. */
    public static final int PANEL_BORDER = 0x18FFE2A0;
    public static final int PANEL_SHADOW = 0x99000000;
    /** Disabled module card. */
    public static final int CARD = 0xFF1E1A12;
    public static final int CARD_HOVER = 0xFF262117;
    /** Enabled module card: sand surface with dark text. */
    public static final int CARD_ON = 0xFFF0DCA8;
    public static final int CARD_ON_HOVER = 0xFFF9E9C0;
    public static final int TEXT = 0xFFFFF8E8;
    public static final int TEXT_DARK = 0xFF1A150B;
    /** Secondary text #A19679. */
    public static final int SUBTEXT = 0xFFA19679;
    public static final int SUBTEXT_DARK = 0xFF6B5D3C;
    /** Row separators, sand at 5%. */
    public static final int HAIRLINE = 0x0DFFE2A0;
    /** Pills, tracks and input backgrounds. */
    public static final int CONTROL = 0xFF242016;
    public static final int CONTROL_HOVER = 0xFF2E291C;
    public static final int CONTROL_ACTIVE = 0xFF393223;
    public static final int CONTROL_BORDER = 0x1AFFE2A0;
    public static final int TRACK_OFF = 0xFF353025;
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
        if (end != 0) {
            return end | 0xFF000000;
        }
        return accent() == UiSettings.DEFAULT_ACCENT ? UiSettings.DEFAULT_ACCENT_END : ColorUtil.lerp(accent(), 0xFFFFFFFF, 0.35f);
    }

    /** Text color that stays readable on the accent color. */
    public static int onAccent() {
        return ColorUtil.luminance(accent()) > 0.6f ? TEXT_DARK : TEXT;
    }
}
