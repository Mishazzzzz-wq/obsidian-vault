package dev.voidvisuals.character;

import dev.voidvisuals.cosmetic.Brush;
import dev.voidvisuals.cosmetic.GuiMesh;
import dev.voidvisuals.cosmetic.Sink;
import dev.voidvisuals.cosmetic.Style;
import dev.voidvisuals.cosmetic.Looks;
import dev.voidvisuals.render.VVLayers;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;

/**
 * Draws characters in place of the player model: on the posed model in the world and the menu
 * preview (through {@code CosmeticFeature}, for you and for synced players), in GUI thumbnails, and
 * as your first-person arm. The vanilla body is hidden by {@code PlayerEntityModelMixin} while a
 * character is drawn in its place.
 */
public final class CharacterRenderer {
    private static final Brush BRUSH = new Brush();
    private static final ShadeSink SHADE = new ShadeSink();
    private static final Rig FEATURE_RIG = new Rig();
    private static final Rig PREVIEW_RIG = new Rig();
    private static final Rig REST_RIG = new Rig();
    private static final Style SCRATCH = new Style();
    private static PlayerEntityRenderState scratchState;
    private static EntityRenderer<?, ?> scratchOwner;
    /** True while we pose the model ourselves, so the hide hook leaves it alone. */
    private static boolean capturing;

    public static final String[] FIRST_PERSON_MODES = {"Character arm", "Vanilla arm", "Hidden"};

    private CharacterRenderer() {
    }

    public static void init() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(client -> Characters.get().tick());
    }

    // ------------------------------------------------------------------ queries used by mixins

    /** Whether the vanilla body of this entity is hidden because a character is drawn in its place. */
    public static boolean hidesBody(int entityId) {
        return !capturing && Looks.character(entityId) != null;
    }

    // ------------------------------------------------------------------ world

    /**
     * Draws a character on the posed player model, from {@code CosmeticFeature}. The sink's space is
     * pose space at the model root (feet), already turned and tilted with the body.
     */
    public static void drawCharacter(Sink out, CharacterModel c, CharacterPrefs prefs, BipedEntityModel<?> model,
                                     int light, float time, float capeSwing, boolean elytra) {
        FEATURE_RIG.capture(model);
        FEATURE_RIG.capeSwing = capeSwing;
        FEATURE_RIG.cape = !elytra;
        SHADE.begin(out, lightFactor(MinecraftClient.getInstance(), light, prefs.style.glow));
        Brush b = begin(SHADE, c, prefs, time);
        b.scale(prefs.style.scale);
        c.draw(b, FEATURE_RIG, prefs);
    }

    /** Poses the player model from the live player and copies its part angles into the rig. */
    private static PlayerEntityRenderState capture(ClientPlayerEntity player, float td, Rig rig, boolean neutralHead) {
        MinecraftClient client = MinecraftClient.getInstance();
        EntityRenderer<? super ClientPlayerEntity, ?> renderer = client.getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof PlayerEntityRenderer<?> playerRenderer)) {
            rig.rest();
            return null;
        }
        @SuppressWarnings("unchecked")
        PlayerEntityRenderer<ClientPlayerEntity> pr = (PlayerEntityRenderer<ClientPlayerEntity>) playerRenderer;
        if (scratchState == null || scratchOwner != renderer) {
            scratchState = pr.createRenderState();
            scratchOwner = renderer;
        }
        PlayerEntityRenderState state = scratchState;
        pr.updateRenderState(player, state, td);
        if (neutralHead) {
            state.relativeHeadYaw = 0f;
            state.pitch = 0f;
        }
        capturing = true;
        try {
            pr.getModel().setAngles(state);
            rig.capture(pr.getModel());
        } finally {
            capturing = false;
        }
        return state;
    }

    private static Brush begin(Sink sink, CharacterModel c, CharacterPrefs prefs, float time) {
        SCRATCH.set(prefs.style);
        return BRUSH.begin(sink, SCRATCH, time);
    }

    /** World light as a brightness multiplier; glow lifts it toward full bright. */
    private static float lightFactor(MinecraftClient client, int packedLight, float glow) {
        int block = (packedLight >> 4) & 0xF;
        int sky = (packedLight >> 20) & 0xF;
        int darkness = client.world != null ? client.world.getAmbientDarkness() : 0;
        float level = Math.max(block, sky - darkness) / 15f;
        float f = 0.28f + 0.72f * level;
        return MathHelper.lerp(MathHelper.clamp(glow, 0f, 1f), f, 1f);
    }

    // ------------------------------------------------------------------ menu

    /** Draws the active character into the menu preview; returns false when none is active. */
    public static boolean renderPreview(GuiMesh mesh, float time) {
        Characters chars = Characters.get();
        CharacterModel c = chars.active();
        if (c == null) {
            return false;
        }
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        Rig rig = REST_RIG.rest();
        if (player != null && capture(player, 1f, PREVIEW_RIG, true) != null) {
            rig = PREVIEW_RIG;
        }
        CharacterPrefs prefs = chars.prefs(c);
        Brush b = begin(mesh, c, prefs, time);
        b.scale(prefs.style.scale);
        c.draw(b, rig, prefs);
        return true;
    }

    /** Draws a character standing at rest, for list thumbnails and the settings preview. */
    public static void renderStill(GuiMesh mesh, CharacterModel c, float time, boolean useScale) {
        CharacterPrefs prefs = Characters.get().prefs(c);
        Brush b = begin(mesh, c, prefs, time);
        if (useScale) {
            b.scale(prefs.style.scale);
        }
        c.draw(b, REST_RIG.rest(), prefs);
    }

    // ------------------------------------------------------------------ first person

    /**
     * Replaces a first-person arm. Returns true when the vanilla arm should not be drawn (the
     * character's arm was submitted instead, or the arm is hidden).
     */
    public static boolean renderFirstPersonArm(OrderedRenderCommandQueue queue, MatrixStack matrices, ModelPart arm,
                                               boolean right, int light) {
        Characters chars = Characters.get();
        CharacterModel c = chars.active();
        if (c == null) {
            return false;
        }
        CharacterPrefs prefs = chars.prefs(c);
        if (prefs.firstPerson == 1) {
            return false;
        }
        if (prefs.firstPerson == 2) {
            return true;
        }
        // Capture the arm's pose now; the queue runs the callback later.
        final float ox = arm.originX / 16f;
        final float oy = arm.originY / 16f;
        final float oz = arm.originZ / 16f;
        final float pitch = arm.pitch;
        final float yaw = arm.yaw;
        final float roll = arm.roll;
        final Part part = right ? Part.RIGHT_ARM : Part.LEFT_ARM;
        final float shade = lightFactor(MinecraftClient.getInstance(), light, prefs.style.glow);
        final float time = (System.nanoTime() / 1_000_000L % 3_600_000L) / 1000f;
        queue.submitCustom(matrices, VVLayers.COLOR, (entry, vc) -> {
            // Reused scratch objects: the callback runs on the render thread, one at a time.
            ARM_SINK.m.set(entry.getPositionMatrix()).translate(ox, oy, oz)
                    .rotateZYX(roll, yaw, pitch).scale(1f, -1f, -1f);
            ARM_SINK.vc = vc;
            SHADE.begin(ARM_SINK, shade);
            Brush b = begin(SHADE, c, prefs, time);
            c.drawPart(b, part, prefs);
        });
        return true;
    }

    /** Writes pose-space triangles straight into a vertex consumer through a matrix. */
    private static final MatrixSink ARM_SINK = new MatrixSink();

    private static final class MatrixSink implements Sink {
        final Matrix4f m = new Matrix4f();
        VertexConsumer vc;

        @Override
        public void triangle(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                             int c1, int c2, int c3, boolean additive) {
            vc.vertex(m, x1, y1, z1).color(c1);
            vc.vertex(m, x2, y2, z2).color(c2);
            vc.vertex(m, x3, y3, z3).color(c3);
            vc.vertex(m, x3, y3, z3).color(c3);
        }

        @Override
        public void glow(float x, float y, float z, float size, int color) {
            // Glow sprites would sit right in front of the camera; skip them for the arm.
        }
    }

    /** Darkens solid triangles by a light factor; glows and additive parts stay bright. */
    private static final class ShadeSink implements Sink {
        private Sink out;
        private float f;

        ShadeSink begin(Sink out, float factor) {
            this.out = out;
            this.f = factor;
            return this;
        }

        @Override
        public void triangle(float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3,
                             int c1, int c2, int c3, boolean additive) {
            if (!additive && f < 0.995f) {
                c1 = scale(c1);
                c2 = scale(c2);
                c3 = scale(c3);
            }
            out.triangle(x1, y1, z1, x2, y2, z2, x3, y3, z3, c1, c2, c3, additive);
        }

        @Override
        public void glow(float x, float y, float z, float size, int color) {
            out.glow(x, y, z, size, color);
        }

        @Override
        public void cull(boolean closed) {
            out.cull(closed);
        }

        private int scale(int c) {
            return ColorUtil.argb(ColorUtil.alpha(c), Math.round(ColorUtil.red(c) * f),
                    Math.round(ColorUtil.green(c) * f), Math.round(ColorUtil.blue(c) * f));
        }
    }
}
