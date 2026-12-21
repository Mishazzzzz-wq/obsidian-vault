package dev.voidvisuals.cosmetic;

import dev.voidvisuals.mixin.ItemRenderStateAccessor;
import dev.voidvisuals.mixin.LayerRenderStateAccessor;
import dev.voidvisuals.render.FrameState;
import dev.voidvisuals.ui.anim.UiClock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.json.Transformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Arm;

/**
 * Draws the equipped weapon cosmetic in place of a held sword, in first and third person and in the
 * wardrobe preview. Called where vanilla would render the item's model (see the held-item mixins),
 * so the hand, swing and arm pose are vanilla's; only the model is swapped. The sword's own display
 * transform is applied first, so the weapon's grip lands where the sword's handle would be.
 */
public final class WeaponRenderer {
    /** Where a vanilla sword sprite is held, in item model space (the sprite spans 0..1). */
    private static final float GRIP_X = 0.22f;
    private static final float GRIP_Y = 0.22f;
    /** First person draws weapons smaller, so big ones don't cover the view. */
    private static final float FIRST_PERSON_SCALE = 0.7f;
    private static final Brush BRUSH = new Brush();
    private static final Pose POSE = new Pose();
    private static ItemStack previewSword;

    private WeaponRenderer() {
    }

    /** The weapon shown in place of this stack for this entity, or null to draw the item as usual. */
    public static Cosmetic weaponFor(int entityId, ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isIn(ItemTags.SWORDS)) {
            return null;
        }
        Look look = Looks.of(entityId);
        return look == null ? null : look.equipped(Slot.WEAPONS);
    }

    /**
     * Draws the weapon instead of the item and returns true, or returns false to let vanilla draw
     * it. The matrices are where vanilla would render the item state.
     */
    public static boolean render(int entityId, ItemStack stack, ItemRenderState itemState, MatrixStack matrices,
                                 OrderedRenderCommandQueue queue, int light) {
        Cosmetic c = weaponFor(entityId, stack);
        if (c == null) {
            return false;
        }
        Look look = Looks.of(entityId);
        matrices.push();
        ItemRenderStateAccessor state = (ItemRenderStateAccessor) itemState;
        ItemDisplayContext ctx = state.vv$displayContext();
        if (state.vv$layerCount() > 0) {
            Transformation t = ((LayerRenderStateAccessor) state.vv$layers()[0]).vv$transform();
            t.apply(ctx != null && ctx.isLeftHand(), matrices.peek());
        } else {
            matrices.translate(-0.5f, -0.5f, -0.5f);
        }
        matrices.translate(GRIP_X, GRIP_Y, 0.5f);
        Style style = look.style(c);
        Pose p = POSE;
        p.preview = !FrameState.worldFrame;
        p.remote = look != Looks.LOCAL;
        p.time = UiClock.nowSeconds();
        p.light = brightness(light);
        Recorder rec = Recorder.obtain();
        Brush b = BRUSH.begin(rec, style, p.time);
        if (ctx != null && ctx.isFirstPerson()) {
            b.scale(FIRST_PERSON_SCALE);
        }
        // Along the sprite's diagonal, like the sword it replaces.
        b.rotZ((float) (-Math.PI / 4));
        b.translate(style.offsetX, style.offsetY, style.offsetZ);
        b.scale(style.scale);
        c.draw(b, p);
        rec.submit(queue, matrices);
        matrices.pop();
        return true;
    }

    /**
     * Wardrobe preview: with a weapon equipped, puts a sword in the main hand when none is held, so
     * the weapon shows on the posed player.
     */
    public static void previewHold(ArmedEntityRenderState state, LivingEntity entity) {
        if (Looks.LOCAL.equipped(Slot.WEAPONS) == null) {
            return;
        }
        boolean right = state.mainArm != Arm.LEFT;
        ItemStack held = right ? state.rightHandItem : state.leftHandItem;
        if (held != null && held.isIn(ItemTags.SWORDS)) {
            return;
        }
        if (previewSword == null) {
            previewSword = new ItemStack(Items.DIAMOND_SWORD);
        }
        var models = MinecraftClient.getInstance().getItemModelManager();
        if (right) {
            state.rightHandItem = previewSword;
            models.updateForLivingEntity(state.rightHandItemState, previewSword, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
            state.rightArmPose = BipedEntityModel.ArmPose.ITEM;
        } else {
            state.leftHandItem = previewSword;
            models.updateForLivingEntity(state.leftHandItemState, previewSword, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity);
            state.leftArmPose = BipedEntityModel.ArmPose.ITEM;
        }
    }

    /** Rough brightness (0.3..1) for packed block and sky light, so handles darken at night. */
    private static float brightness(int light) {
        int block = (light >> 4) & 0xF;
        int sky = (light >> 20) & 0xF;
        MinecraftClient client = MinecraftClient.getInstance();
        float dark = client.world != null ? client.world.getAmbientDarkness() / 11f : 0f;
        float level = Math.max(block, sky * (1f - 0.8f * dark)) / 15f;
        return 0.3f + 0.7f * level;
    }
}
