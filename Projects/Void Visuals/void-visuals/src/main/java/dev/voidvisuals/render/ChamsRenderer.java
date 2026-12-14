package dev.voidvisuals.render;

import dev.voidvisuals.module.Modules;
import dev.voidvisuals.module.impl.visuals.Chams;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/**
 * Re-submits a model with the chams layers right after vanilla submitted it. Both layers are
 * depth-tested against the scene, so chams only ever cover the parts of an entity you can already
 * see: there is no through-walls mode.
 */
public final class ChamsRenderer {
    private ChamsRenderer() {
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void model(OrderedRenderCommandQueue queue, Model model, Object state, MatrixStack matrices, Identifier texture, int light) {
        Chams chams = Modules.CHAMS;
        if (chams.fill()) {
            queue.submitModel(model, state, matrices, VVLayers.chamsFill(texture), light, OverlayTexture.DEFAULT_UV,
                    chams.fillColor(), null, 0, null);
        }
        if (chams.outline()) {
            queue.submitModel(model, state, matrices, VVLayers.chamsOutline(texture), light, chams.outlineOverlay(),
                    chams.outlineColor(), null, 0, null);
        }
    }

    /** Staff Alert's outline: the same depth-tested inverted hull as the chams outline, in its own color. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void staffOutline(OrderedRenderCommandQueue queue, Model model, Object state, MatrixStack matrices, Identifier texture,
                                    int light) {
        queue.submitModel(model, state, matrices, VVLayers.chamsOutline(texture), light, Modules.STAFF_ALERT.outlineOverlay(),
                Modules.STAFF_ALERT.outlineColor(), null, 0, null);
    }

    public static void part(OrderedRenderCommandQueue queue, ModelPart part, MatrixStack matrices, Identifier texture, int light) {
        Chams chams = Modules.CHAMS;
        if (chams.fill()) {
            queue.submitModelPart(part, matrices, VVLayers.chamsFill(texture), light, OverlayTexture.DEFAULT_UV, null,
                    chams.fillColor(), null);
        }
        if (chams.outline()) {
            queue.submitModelPart(part, matrices, VVLayers.chamsOutline(texture), light, chams.outlineOverlay(), null,
                    chams.outlineColor(), null);
        }
    }
}
