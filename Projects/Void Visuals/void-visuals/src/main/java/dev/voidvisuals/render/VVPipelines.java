package dev.voidvisuals.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import net.minecraft.client.gl.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.voidvisuals.VoidVisuals;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/**
 * Every render pipeline the mod adds. Pipelines are registered with vanilla's registry so they are
 * compiled together with vanilla shaders on resource reload (errors show up in the log at startup,
 * not mid-game). {@link #init()} only forces this class to load early.
 *
 * <p>World pipelines use the default LEQUAL depth test, so effects are hidden behind blocks. The one
 * exception is the two {@code XRAY_*} pipelines, used only by Geode Finder and Storage ESP (off by
 * default), which draw its highlights through terrain.
 */
public final class VVPipelines {
    /** Signed-distance rounded rectangles for the whole UI. Drawn inside the vanilla GUI batch. */
    public static final RenderPipeline ROUNDED_RECT = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/rounded_rect"))
                    .withVertexShader(id("core/rounded_rect"))
                    .withFragmentShader(id("core/rounded_rect"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .build());

    /** Translucent flat-colored world quads (rings, wings, cube faces). Depth-tested, no depth write. */
    public static final RenderPipeline WORLD_COLOR = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/world_color"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build());

    /**
     * Cosmetics and characters drawn on a player model: like {@link #WORLD_COLOR} but writing depth,
     * so the nearest surface wins whatever order the entity queue draws the body and the cosmetic in.
     */
    public static final RenderPipeline COSMETIC_COLOR = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/cosmetic_color"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(true)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build());

    /** Geode Finder and Storage ESP fill: like {@link #WORLD_COLOR} but drawn over terrain (no depth test). */
    public static final RenderPipeline XRAY_COLOR = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/xray_color"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build());

    /** Geode Finder and Storage ESP outlines: vanilla's line shader drawn over terrain (no depth test). */
    public static final RenderPipeline XRAY_LINES = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_PROJECTION_FOG_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(id("pipeline/xray_lines"))
                    .withVertexShader("core/rendertype_lines")
                    .withFragmentShader("core/rendertype_lines")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_NORMAL_LINE_WIDTH, VertexFormat.DrawMode.LINES)
                    .build());

    /** Same as {@link #WORLD_COLOR} with additive blending, for glows. */
    public static final RenderPipeline WORLD_COLOR_ADDITIVE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/world_color_additive"))
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .build());

    /** Soft round additive sprites (particles, fireflies, halos). Depth-tested. */
    public static final RenderPipeline WORLD_GLOW = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/world_glow"))
                    .withVertexShader(id("core/world_glow"))
                    .withFragmentShader(id("core/world_glow"))
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .build());

    /**
     * {@link #WORLD_GLOW} for the menu's player preview: additive blending into the preview's
     * transparent buffer leaves the alpha low, which darkens the menu where the buffer is drawn, so
     * the menu blends glows normally instead.
     */
    public static final RenderPipeline GUI_GLOW = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/gui_glow"))
                    .withVertexShader(id("core/world_glow"))
                    .withFragmentShader(id("core/world_glow"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_TEXTURE_COLOR, VertexFormat.DrawMode.QUADS)
                    .build());

    /**
     * Chams fill: re-draws an entity model in a flat translucent color. LEQUAL depth test against the
     * model that was just drawn, so it only covers the visible surface and never shows through walls.
     */
    public static final RenderPipeline CHAMS_FILL = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/chams_fill"))
                    .withVertexShader(id("core/chams_fill"))
                    .withFragmentShader(id("core/chams_fill"))
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withDepthBias(-1.0F, -10.0F)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .build());

    /** Chams outline: inverted hull (back faces pushed out along normals). Depth-tested like any model. */
    public static final RenderPipeline CHAMS_OUTLINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/chams_outline"))
                    .withVertexShader(id("core/chams_outline"))
                    .withFragmentShader(id("core/chams_outline"))
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .build());

    /** Glass hands: tinted see-through arm with a fresnel rim. */
    public static final RenderPipeline GLASS = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(id("pipeline/glass"))
                    .withVertexShader(id("core/glass"))
                    .withFragmentShader(id("core/glass"))
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .build());

    /** Procedural sky, drawn as one fullscreen triangle in place of vanilla's sky disc. */
    public static final RenderPipeline SKY = post("sky");

    // Fullscreen post-processing passes. All share the VVPost uniform block (see include/vvpost.glsl).
    public static final RenderPipeline POST_BLIT = post("blit", "InSampler");
    public static final RenderPipeline POST_THRESHOLD = post("threshold", "InSampler", "DepthSampler");
    public static final RenderPipeline POST_BLUR = post("blur", "InSampler");
    public static final RenderPipeline POST_GRADE = post("grade", "SceneSampler", "BloomSampler");
    public static final RenderPipeline POST_FOG_BLUR = post("fog_blur", "SceneSampler", "BlurSampler", "DepthSampler");
    public static final RenderPipeline POST_RIPPLE = post("ripple", "SceneSampler", "DepthSampler");
    public static final RenderPipeline POST_SKY_FX = post("sky_fx", "SceneSampler", "BloomSampler", "DepthSampler");

    private VVPipelines() {
    }

    public static void init() {
        // Class loading registers the pipelines above.
    }

    private static RenderPipeline post(String name, String... samplers) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.POST_EFFECT_PROCESSOR_SNIPPET)
                .withLocation(id("pipeline/post_" + name))
                .withVertexShader("core/screenquad")
                .withFragmentShader(id("post/" + name))
                .withUniform("VVPost", UniformType.UNIFORM_BUFFER);
        for (String sampler : samplers) {
            builder.withSampler(sampler);
        }
        return RenderPipelines.register(builder.build());
    }

    static Identifier id(String path) {
        return Identifier.of(VoidVisuals.MOD_ID, path);
    }
}
