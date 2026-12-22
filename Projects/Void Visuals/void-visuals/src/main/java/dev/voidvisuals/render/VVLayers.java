package dev.voidvisuals.render;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Render layers built on {@link VVPipelines}. Per-texture layers are cached like vanilla's. */
public final class VVLayers {
    public static final RenderLayer COLOR = RenderLayer.of("voidvisuals_color",
            RenderSetup.builder(VVPipelines.WORLD_COLOR).translucent().expectedBufferSize(1 << 16).build());
    public static final RenderLayer COSMETIC = RenderLayer.of("voidvisuals_cosmetic",
            RenderSetup.builder(VVPipelines.COSMETIC_COLOR).translucent().expectedBufferSize(1 << 16).build());
    /** {@link #COSMETIC} for shapes that are fully solid: skips sorting them by distance every frame. */
    public static final RenderLayer COSMETIC_SOLID = RenderLayer.of("voidvisuals_cosmetic_solid",
            RenderSetup.builder(VVPipelines.COSMETIC_COLOR).expectedBufferSize(1 << 16).build());
    public static final RenderLayer COLOR_ADDITIVE = RenderLayer.of("voidvisuals_color_additive",
            RenderSetup.builder(VVPipelines.WORLD_COLOR_ADDITIVE).translucent().expectedBufferSize(1 << 16).build());
    public static final RenderLayer XRAY_COLOR = RenderLayer.of("voidvisuals_xray_color",
            RenderSetup.builder(VVPipelines.XRAY_COLOR).translucent().expectedBufferSize(1 << 16).build());
    public static final RenderLayer XRAY_LINES = RenderLayer.of("voidvisuals_xray_lines",
            RenderSetup.builder(VVPipelines.XRAY_LINES).expectedBufferSize(1 << 16).build());
    public static final RenderLayer GLOW = RenderLayer.of("voidvisuals_glow",
            RenderSetup.builder(VVPipelines.WORLD_GLOW).translucent().expectedBufferSize(1 << 16).build());
    public static final RenderLayer GUI_GLOW = RenderLayer.of("voidvisuals_gui_glow",
            RenderSetup.builder(VVPipelines.GUI_GLOW).translucent().expectedBufferSize(1 << 16).build());

    private static final Map<Identifier, RenderLayer> CHAMS_FILL = new HashMap<>();
    private static final Map<Identifier, RenderLayer> CHAMS_OUTLINE = new HashMap<>();
    private static final Map<Identifier, RenderLayer> GLASS = new HashMap<>();

    private VVLayers() {
    }

    public static RenderLayer chamsFill(Identifier texture) {
        return CHAMS_FILL.computeIfAbsent(texture, t -> RenderLayer.of("voidvisuals_chams_fill",
                RenderSetup.builder(VVPipelines.CHAMS_FILL).texture("Sampler0", t).translucent().build()));
    }

    public static RenderLayer chamsOutline(Identifier texture) {
        return CHAMS_OUTLINE.computeIfAbsent(texture, t -> RenderLayer.of("voidvisuals_chams_outline",
                RenderSetup.builder(VVPipelines.CHAMS_OUTLINE).texture("Sampler0", t).translucent().build()));
    }

    public static RenderLayer glass(Identifier texture) {
        return GLASS.computeIfAbsent(texture, t -> RenderLayer.of("voidvisuals_glass",
                RenderSetup.builder(VVPipelines.GLASS).texture("Sampler0", t).translucent().build()));
    }
}
