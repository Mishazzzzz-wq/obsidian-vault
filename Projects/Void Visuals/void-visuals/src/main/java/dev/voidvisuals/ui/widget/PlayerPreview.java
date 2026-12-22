package dev.voidvisuals.ui.widget;

import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterRenderer;
import dev.voidvisuals.character.Characters;
import dev.voidvisuals.cosmetic.CosmeticRenderer;
import dev.voidvisuals.cosmetic.GuiMesh;
import dev.voidvisuals.render.gui.FontStyle;
import dev.voidvisuals.render.gui.Shapes;
import dev.voidvisuals.render.gui.TextDraw;
import dev.voidvisuals.ui.Theme;
import dev.voidvisuals.ui.anim.UiClock;
import dev.voidvisuals.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Rotating 3D preview of your player wearing the current wardrobe. Drag to spin, scroll to zoom;
 * it turns slowly on its own when left alone. Needs a world (the player entity) to draw the body.
 */
public final class PlayerPreview extends Widget {
    private static final float TILT = 0.12f;
    /** Blocks kept free above the feet: the player plus a tall hat or halo. */
    private static final float HEADROOM = 2.3f;
    private static final String DEV_ZOOMS = System.getProperty("voidvisuals.devPreviewZooms");
    private long devZoomStart;
    private int devZoomStep = -1;
    private final GuiMesh mesh = new GuiMesh();
    private float yaw = (float) Math.toRadians(-25);
    private float yawVelocity;
    private float zoom = 1f;
    private boolean dragging;
    private float lastDragX;
    private long lastInput;
    private long lastFrame = dev.voidvisuals.ui.anim.UiClock.nanoTime();
    private final Vector2f tmp = new Vector2f();
    /** When set and not the active character, the preview shows this character instead of you. */
    private CharacterModel focus;

    public PlayerPreview focus(CharacterModel character) {
        this.focus = character;
        return this;
    }

    @Override
    public void render(DrawContext ctx, float mouseX, float mouseY, float delta) {
        long now = dev.voidvisuals.ui.anim.UiClock.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        String devYaw = System.getProperty("voidvisuals.devPreviewYaw");
        if (devYaw != null) {
            // Dev screenshots: a fixed angle instead of the idle spin.
            yaw = (float) Math.toRadians(Float.parseFloat(devYaw));
        } else if (!dragging) {
            // Momentum after a drag, then a gentle idle spin.
            yaw += yawVelocity * dt;
            yawVelocity *= (float) Math.exp(-dt * 3.0);
            if (UiClock.nowMs() - lastInput > 2500L) {
                yaw += dt * 0.5f;
            }
        }
        if (DEV_ZOOMS != null) {
            devZoom();
        }
        int accent = Theme.accent();
        Shapes.rect(ctx, x, y, width, height, Theme.TILE_RADIUS, Theme.CARD);
        Shapes.gradientV(ctx, x, y + height * 0.55f, width, height * 0.45f, Theme.TILE_RADIUS,
                ColorUtil.withAlpha(accent, 0), ColorUtil.withAlpha(accent, 0x26));
        Shapes.outline(ctx, x, y, width, height, Theme.TILE_RADIUS, 1f, 0x0DFFFFFF);
        float floorY = y + height - 22f;
        float scale = Math.min(width * 0.55f, (height - 44f) / HEADROOM) * zoom;
        float feetX = x + width * 0.5f;
        // The feet stand on the floor line. Zoomed in past the panel's height, the head stays in view
        // and the feet leave at the bottom instead.
        float feetY = Math.max(floorY, y + 8f + HEADROOM * scale);
        if (feetY < y + height - 3f) {
            Shapes.shadow(ctx, feetX - 26f * zoom, feetY - 3f, 52f * zoom, 6f, 3f, 6f, 0x70000000);
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        CharacterModel active = Characters.get().active();
        boolean other = focus != null && focus != active;
        boolean character = other || active != null;
        if (player != null && !other) {
            // With a character on, the vanilla body hides itself; armor still shows.
            drawPlayer(ctx, player, feetX, feetY, scale);
        } else if (!character) {
            TextDraw.drawCentered(ctx, "Join a world to see yourself", FontStyle.SMALL, feetX,
                    y + 18f, Theme.SUBTEXT);
        }
        // With a player, the character and cosmetics are drawn on the posed model by CosmeticFeature.
        // Without one (title screen), or for another character, they are projected into a mesh.
        if (player == null || other) {
            float t = UiClock.nowSeconds();
            mesh.begin(feetX, feetY, scale, yaw, TILT, -1e9f);
            if (other) {
                CharacterRenderer.renderStill(mesh, focus, t, true);
            } else {
                CharacterRenderer.renderPreview(mesh, t);
                CosmeticRenderer.renderPreview(mesh, t);
            }
            mesh.submit(ctx, (int) x, (int) y, (int) Math.ceil(x + width), (int) Math.ceil(y + height));
        }
        TextDraw.drawCentered(ctx, "Drag · scroll to zoom", FontStyle.SMALL, feetX, y + height - 7f,
                ColorUtil.fade(Theme.SUBTEXT, 0.8f));
    }

    /** Dev-only: with -Dvoidvisuals.devPreviewZooms=0.6,1,1.8 the zoom steps through the list, 3 s each. */
    private void devZoom() {
        String[] zooms = DEV_ZOOMS.split(",");
        if (devZoomStart == 0L) {
            devZoomStart = UiClock.nowMs();
        }
        int step = (int) Math.min(zooms.length - 1, (UiClock.nowMs() - devZoomStart) / 3000L);
        float next = Float.parseFloat(zooms[step].trim());
        if (step != devZoomStep) {
            devZoomStep = step;
            dev.voidvisuals.VoidVisuals.LOGGER.info("VVZOOM {}", next);
        }
        zoom = next;
    }

    private void drawPlayer(DrawContext ctx, ClientPlayerEntity player, float feetX, float feetY, float scale) {
        MinecraftClient client = MinecraftClient.getInstance();
        EntityRenderer<? super ClientPlayerEntity, ?> renderer = client.getEntityRenderDispatcher().getRenderer(player);
        EntityRenderState state = renderer.getAndUpdateRenderState(player, 1f);
        state.light = 15728880;
        if (state instanceof net.minecraft.client.render.entity.state.ArmedEntityRenderState armed) {
            dev.voidvisuals.cosmetic.WeaponRenderer.previewHold(armed, player);
        }
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyYaw = 180f + (float) Math.toDegrees(yaw);
            living.relativeHeadYaw = 0f;
            living.pitch = 0f;
            living.width /= living.baseScale;
            living.height /= living.baseScale;
            living.baseScale = 1f;
        }
        // The GUI entity renderer works in screen pixels, so map our panel-local box to the screen.
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        float s = (float) Math.sqrt(pose.m00 * pose.m00 + pose.m01 * pose.m01);
        pose.transformPosition(x, y, tmp);
        int x1 = Math.round(tmp.x);
        int y1 = Math.round(tmp.y);
        pose.transformPosition(x + width, y + this.height, tmp);
        int x2 = Math.round(tmp.x);
        int y2 = Math.round(tmp.y);
        // The renderer's origin is the center of the box and +Y points down, in blocks. The entity's own
        // origin is its feet, so move that to the floor line; this keeps the feet there at every zoom.
        float boxMidY = y + this.height * 0.5f;
        Vector3f translation = new Vector3f(0f, (feetY - boxMidY) / scale, 0f);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).rotateX(-TILT);
        ctx.addEntity(state, scale * s, translation, rotation, null, x1, y1, x2, y2);
    }

    @Override
    public boolean mouseClicked(float mouseX, float mouseY, int button) {
        if (button == 0 && isMouseOver(mouseX, mouseY)) {
            dragging = true;
            lastDragX = mouseX;
            yawVelocity = 0f;
            lastInput = UiClock.nowMs();
            return true;
        }
        return false;
    }

    @Override
    public void mouseDragged(float mouseX, float mouseY, int button) {
        if (dragging) {
            float d = (mouseX - lastDragX) * 0.02f;
            yaw += d;
            yawVelocity = d * 30f;
            lastDragX = mouseX;
            lastInput = UiClock.nowMs();
        }
    }

    @Override
    public void mouseReleased(float mouseX, float mouseY, int button) {
        dragging = false;
    }

    @Override
    public boolean mouseScrolled(float mouseX, float mouseY, double amount) {
        if (!isMouseOver(mouseX, mouseY)) {
            return false;
        }
        zoom = Math.max(0.6f, Math.min(1.8f, zoom + (float) amount * 0.1f));
        lastInput = UiClock.nowMs();
        return true;
    }
}
