package dev.voidvisuals.render.gui;

import dev.voidvisuals.VoidVisuals;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.util.Identifier;

/**
 * The bundled Inter text styles. Each style exists as four font definitions rasterized at
 * oversample 1-4 (assets/voidvisuals/font/&lt;name&gt;_&lt;n&gt;.json); {@link TextDraw} picks the one
 * that maps glyph texels 1:1 to screen pixels at the current GUI scale, so text stays sharp.
 */
public enum FontStyle {
    /** Page titles: Inter SemiBold 16. */
    TITLE("title", 16f),
    /** Tile labels and section titles: Inter SemiBold 12. */
    HEADING("heading", 12f),
    /** Card names and setting labels: Inter Medium 10. */
    LABEL("label", 10f),
    /** Subtitles and descriptions: Inter Regular 9. */
    SMALL("small", 9f),
    /** Values, buttons and key names: Inter Medium 9. */
    SMALL_MEDIUM("small_medium", 9f),
    /** Upper-case section captions: Inter SemiBold 7.5. */
    CAPTION("caption", 7.5f),
    /** The "VV" monogram: Inter Bold 24. */
    DISPLAY("display", 24f);

    public static final int MAX_OVERSAMPLE = 4;
    /** Inter's cap height as a fraction of the em size. */
    private static final float CAP_HEIGHT = 0.727f;

    private final float size;
    private final Style[] styles = new Style[MAX_OVERSAMPLE];

    FontStyle(String name, float size) {
        this.size = size;
        for (int i = 0; i < MAX_OVERSAMPLE; i++) {
            Identifier id = Identifier.of(VoidVisuals.MOD_ID, name + "_" + (i + 1));
            styles[i] = Style.EMPTY.withFont(new StyleSpriteSource.Font(id));
        }
    }

    public float size() {
        return size;
    }

    /** Height of capital letters, used to center text vertically on its visual middle. */
    public float capHeight() {
        return size * CAP_HEIGHT;
    }

    Style style(int oversample) {
        return styles[Math.max(1, Math.min(MAX_OVERSAMPLE, oversample)) - 1];
    }
}
