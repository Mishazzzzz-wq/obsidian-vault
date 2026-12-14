package dev.voidvisuals.render.post;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.voidvisuals.compat.Compat;
import dev.voidvisuals.module.Modules;
import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.render.VVPipelines;
import dev.voidvisuals.render.world.Shockwaves;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import org.lwjgl.system.MemoryStack;

import java.util.Arrays;
import java.util.OptionalInt;
import java.util.function.Supplier;

/**
 * Fullscreen effects, run in two places:
 * <ul>
 *   <li>{@link #worldStage()}: right after the world is drawn, while its depth buffer is intact and
 *   before the hand. Shader Skies, Fog Blur and the shockwave ripple run here.</li>
 *   <li>{@link #beforeGui()} / {@link #afterGui()}: color grading (Vibrant / Pale), bloom and vignettes.
 *   With "Keep UI unaffected" the grade runs before the GUI; otherwise after it.</li>
 * </ul>
 * Every pass is skipped when nothing needs it, and everything steps aside for Iris shader packs.
 * Intermediate images are allocated once per window size.
 */
public final class PostFx {
    private static final int UBO_SIZE = 64 * 2 + 16 * 8 + 16 * 4 + 16 * 4;
    private static final Supplier<String> PASS_LABEL = () -> "Void Visuals post";
    private static final float[] P = new float[32];
    private static final float[] RINGS = new float[16];
    private static final float[] RING_PARAMS = new float[16];

    private static final Target SCENE = new Target("scene", 1);
    private static final Target HALF_A = new Target("half a", 2);
    private static final Target HALF_B = new Target("half b", 2);
    private static final GpuBuffer[] UBOS = new GpuBuffer[12];
    private static int uboCursor;

    private PostFx() {
    }

    /** Effects that need world depth. Called just before vanilla clears depth for the hand. */
    private static final int PERF_POST = dev.voidvisuals.perf.Perf.id("Post FX");
    private static final int PERF_SKY = dev.voidvisuals.perf.Perf.id("Custom Sky");

    public static void worldStage() {
        long perf = dev.voidvisuals.perf.Perf.start();
        try {
            worldStageImpl();
        } finally {
            dev.voidvisuals.perf.Perf.end(PERF_POST, perf);
        }
    }

    private static void worldStageImpl() {
        if (Compat.shaderPackActive()) {
            return;
        }
        boolean skyFx = Modules.SHADER_SKIES.isEnabled();
        boolean fogBlur = Modules.ATMOSPHERE.fogBlurActive();
        boolean ripple = Modules.SHOCKWAVE.rippleEnabled() && Shockwaves.hasRipples();
        if (!skyFx && !fogBlur && !ripple) {
            return;
        }
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        begin(fb);
        GpuTextureView main = fb.getColorAttachmentView();
        GpuTextureView depth = fb.getDepthAttachmentView();

        if (skyFx) {
            blit(main, SCENE.view);
            clear();
            Modules.SHADER_SKIES.fillThreshold(P);
            run(VVPipelines.POST_THRESHOLD, HALF_A.view, "InSampler", SCENE.view, "DepthSampler", depth, null, null);
            blur(1.5f, 2);
            clear();
            Modules.SHADER_SKIES.fillComposite(P);
            run(VVPipelines.POST_SKY_FX, main, "SceneSampler", SCENE.view, "BloomSampler", HALF_A.view, "DepthSampler", depth);
        }
        if (fogBlur) {
            blit(main, SCENE.view);
            blit(SCENE.view, HALF_A.view);
            blur(Modules.ATMOSPHERE.fogBlurSpread(), 2);
            clear();
            Modules.ATMOSPHERE.fillFogBlur(P);
            run(VVPipelines.POST_FOG_BLUR, main, "SceneSampler", SCENE.view, "BlurSampler", HALF_A.view, "DepthSampler", depth);
        }
        if (ripple) {
            blit(main, SCENE.view);
            clear();
            int n = Shockwaves.collectRipples(RINGS, RING_PARAMS, FrameState.cameraPos.x, FrameState.cameraPos.y, FrameState.cameraPos.z);
            P[0] = n;
            if (n > 0) {
                run(VVPipelines.POST_RIPPLE, main, "SceneSampler", SCENE.view, "DepthSampler", depth, null, null);
            }
        }
    }

    /** Grade and vignettes that belong under the HUD. Called just before the GUI is drawn. */
    public static void beforeGui() {
        long perf = dev.voidvisuals.perf.Perf.start();
        try {
            beforeGuiImpl();
        } finally {
            dev.voidvisuals.perf.Perf.end(PERF_POST, perf);
        }
    }

    private static void beforeGuiImpl() {
        if (!FrameState.worldFrame || Compat.shaderPackActive()) {
            return;
        }
        boolean color = colorGradeActive() && keepUi();
        boolean damage = Modules.DAMAGE_TINT.isEnabled() && Modules.DAMAGE_TINT.vignetteStrength() > 0.001f;
        if (color || damage) {
            grade(color, damage);
        }
    }

    /** Grade over the GUI too, when "Keep UI unaffected" is off. Ends the world frame. */
    public static void afterGui() {
        boolean worldFrame = FrameState.worldFrame;
        FrameState.worldFrame = false;
        if (!worldFrame || Compat.shaderPackActive()) {
            return;
        }
        if (colorGradeActive() && !keepUi()) {
            grade(true, false);
        }
    }

    private static boolean colorGradeActive() {
        return Modules.VIBRANT.isEnabled() || Modules.PALE.isEnabled();
    }

    private static boolean keepUi() {
        return Modules.VIBRANT.isEnabled() ? Modules.VIBRANT.keepUi() : Modules.PALE.keepUi();
    }

    private static void grade(boolean color, boolean damage) {
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        begin(fb);
        GpuTextureView main = fb.getColorAttachmentView();
        blit(main, SCENE.view);
        float bloom = color && Modules.VIBRANT.isEnabled() ? Modules.VIBRANT.bloom() : 0f;
        if (bloom > 0.001f) {
            clear();
            P[0] = 0.62f;
            P[1] = 0.25f;
            run(VVPipelines.POST_THRESHOLD, HALF_A.view, "InSampler", SCENE.view, "DepthSampler", fb.getDepthAttachmentView(), null, null);
            blur(2f, 2);
        }
        clear();
        // Neutral grade: identity color transform and no vignettes.
        P[0] = 1f;
        P[1] = 1f;
        P[2] = 1f;
        P[3] = bloom;
        P[4] = 1f;
        P[5] = 1f;
        P[6] = 1f;
        P[8] = 1f;
        P[9] = 1f;
        P[10] = 1f;
        P[13] = 0.6f;
        P[14] = 0.5f;
        P[24] = 0.55f;
        P[25] = 0.45f;
        if (color) {
            if (Modules.VIBRANT.isEnabled()) {
                Modules.VIBRANT.fillGrade(P);
            } else {
                Modules.PALE.fillGrade(P);
            }
        }
        if (damage) {
            Modules.DAMAGE_TINT.fillVignette(P);
        }
        run(VVPipelines.POST_GRADE, main, "SceneSampler", SCENE.view, "BloomSampler", HALF_A.view, null, null);
    }

    /** Ping-pong separable blur on HALF_A (result ends in HALF_A). */
    private static void blur(float spread, int iterations) {
        int q = dev.voidvisuals.VoidVisuals.config().ui().postQualityLevel();
        if (q < 2 && iterations > 1) {
            // Fewer passes with a wider spread give nearly the same softness.
            spread *= (float) Math.sqrt(iterations);
            iterations = 1;
        }
        if (q == 0) {
            spread *= 0.5f;
        }
        float tx = spread / HALF_A.width;
        float ty = spread / HALF_A.height;
        for (int i = 0; i < iterations; i++) {
            clear();
            P[0] = tx;
            P[1] = 0f;
            run(VVPipelines.POST_BLUR, HALF_B.view, "InSampler", HALF_A.view, null, null, null, null);
            clear();
            P[0] = 0f;
            P[1] = ty;
            run(VVPipelines.POST_BLUR, HALF_A.view, "InSampler", HALF_B.view, null, null, null, null);
        }
    }

    private static void blit(GpuTextureView from, GpuTextureView to) {
        try (RenderPass pass = encoder().createRenderPass(PASS_LABEL, to, OptionalInt.empty())) {
            pass.setPipeline(VVPipelines.POST_BLIT);
            pass.bindTexture("InSampler", from, sampler(FilterMode.LINEAR));
            pass.draw(0, 3);
        }
    }

    /** Draws one fullscreen pass with the current {@link #P} values. Null sampler names are skipped. */
    private static void run(RenderPipeline pipeline, GpuTextureView target, String s1, GpuTextureView t1,
                            String s2, GpuTextureView t2, String s3, GpuTextureView t3) {
        GpuBuffer ubo = nextUbo();
        upload(ubo);
        try (RenderPass pass = encoder().createRenderPass(PASS_LABEL, target, OptionalInt.empty())) {
            pass.setPipeline(pipeline);
            pass.setUniform("VVPost", ubo);
            bind(pass, s1, t1);
            bind(pass, s2, t2);
            bind(pass, s3, t3);
            pass.draw(0, 3);
        }
    }

    private static void bind(RenderPass pass, String name, GpuTextureView view) {
        if (name != null) {
            boolean depth = name.equals("DepthSampler");
            pass.bindTexture(name, view, sampler(depth ? FilterMode.NEAREST : FilterMode.LINEAR));
        }
    }

    private static GpuSampler sampler(FilterMode mode) {
        return RenderSystem.getSamplerCache().get(mode);
    }

    private static CommandEncoder encoder() {
        return RenderSystem.getDevice().createCommandEncoder();
    }

    private static void clear() {
        Arrays.fill(P, 0f);
    }

    /** Draws the custom sky (see {@code post/sky.fsh}) over the main framebuffer. */
    public static void drawSky(float[] params) {
        long perf = dev.voidvisuals.perf.Perf.start();
        try {
            drawSkyImpl(params);
        } finally {
            dev.voidvisuals.perf.Perf.end(PERF_SKY, perf);
        }
    }

    private static void drawSkyImpl(float[] params) {
        System.arraycopy(params, 0, P, 0, 32);
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        GpuBuffer ubo = skyUbo();
        upload(ubo);
        try (RenderPass pass = encoder().createRenderPass(PASS_LABEL, fb.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(VVPipelines.SKY);
            pass.setUniform("VVPost", ubo);
            pass.draw(0, 3);
        }
    }

    private static GpuBuffer skyUbo;

    private static GpuBuffer skyUbo() {
        if (skyUbo == null) {
            skyUbo = RenderSystem.getDevice().createBuffer(() -> "Void Visuals sky UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UBO_SIZE);
        }
        return skyUbo;
    }

    /** Each pass in a frame gets its own uniform buffer so no buffer is rewritten while queued. */
    private static GpuBuffer nextUbo() {
        int i = uboCursor++ % UBOS.length;
        if (UBOS[i] == null) {
            UBOS[i] = RenderSystem.getDevice().createBuffer(() -> "Void Visuals post UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UBO_SIZE);
        }
        return UBOS[i];
    }

    private static void upload(GpuBuffer buffer) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder b = Std140Builder.onStack(stack, UBO_SIZE);
            b.putMat4f(FrameState.VIEW_PROJ).putMat4f(FrameState.INV_VIEW_PROJ);
            for (int i = 0; i < 8; i++) {
                b.putVec4(P[i * 4], P[i * 4 + 1], P[i * 4 + 2], P[i * 4 + 3]);
            }
            for (int i = 0; i < 4; i++) {
                b.putVec4(RINGS[i * 4], RINGS[i * 4 + 1], RINGS[i * 4 + 2], RINGS[i * 4 + 3]);
            }
            for (int i = 0; i < 4; i++) {
                b.putVec4(RING_PARAMS[i * 4], RING_PARAMS[i * 4 + 1], RING_PARAMS[i * 4 + 2], RING_PARAMS[i * 4 + 3]);
            }
            encoder().writeToBuffer(buffer.slice(0, UBO_SIZE), b.get());
        }
    }

    private static void begin(Framebuffer fb) {
        uboCursor = 0;
        SCENE.ensure(fb.textureWidth, fb.textureHeight);
        // Post Effects Quality: Low blurs at quarter resolution, Medium and High at half.
        int div = dev.voidvisuals.VoidVisuals.config().ui().postQualityLevel() == 0 ? 4 : 2;
        HALF_A.divisor = div;
        HALF_B.divisor = div;
        HALF_A.ensure(fb.textureWidth, fb.textureHeight);
        HALF_B.ensure(fb.textureWidth, fb.textureHeight);
    }

    /** An offscreen color image, recreated when the window size changes. */
    private static final class Target {
        private final String label;
        int divisor;
        GpuTexture texture;
        GpuTextureView view;
        int width;
        int height;

        Target(String label, int divisor) {
            this.label = label;
            this.divisor = divisor;
        }

        void ensure(int fullWidth, int fullHeight) {
            int w = Math.max(1, fullWidth / divisor);
            int h = Math.max(1, fullHeight / divisor);
            if (texture != null && w == width && h == height) {
                return;
            }
            if (view != null) {
                view.close();
            }
            if (texture != null) {
                texture.close();
            }
            GpuDevice device = RenderSystem.getDevice();
            texture = device.createTexture("Void Visuals " + label,
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST,
                    TextureFormat.RGBA8, w, h, 1, 1);
            view = device.createTextureView(texture);
            width = w;
            height = h;
        }
    }
}
