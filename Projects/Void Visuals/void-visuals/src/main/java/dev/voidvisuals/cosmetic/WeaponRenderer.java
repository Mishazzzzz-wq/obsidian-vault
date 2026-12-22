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
import net.minecraft.util.Arm;
import org.joml.Vector3f;

import java.util.EnumMap;
import java.util.Map;

/**
 * Draws the equipped weapon cosmetic in place of a held sword, axe, mace or trident, in first and
 * third person and in the wardrobe preview, and resizes held weapons. Called where vanilla would render the item's model (see the held-item mixins),
 * so the hand, swing and arm pose are vanilla's; only the model is swapped. The item's own display
 * transform is applied first, so the weapon's grip lands where the item's handle would be.
 */
public final class WeaponRenderer {
    private static final Brush BRUSH = new Brush();
    private static final Pose POSE = new Pose();
    private static final MatrixStack PIVOT_MATRICES = new MatrixStack();
    private static final Vector3f PIVOT = new Vector3f();
    /** One stack per type for the wardrobe preview, made when first shown. */
    private static final Map<WeaponType, ItemStack> PREVIEW = new EnumMap<>(WeaponType.class);

    private WeaponRenderer() {
    }

    /** The weapon shown in place of this stack for this entity, or null to draw the item as usual. */
    public static Cosmetic weaponFor(int entityId, ItemStack stack) {
        WeaponType type = WeaponType.of(stack);
        if (type == null) {
            return null;
        }
        Look look = Looks.of(entityId);
        return look == null ? null : look.equipped(type.slot());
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
        WeaponType type = WeaponType.of(stack);
        ItemDisplayContext ctx = ((ItemRenderStateAccessor) itemState).vv$displayContext();
        matrices.push();
        applyDisplay(itemState, matrices);
        matrices.translate(type.gripX, type.gripY, type.gripZ);
        Style style = look.style(c);
        Pose p = POSE;
        p.preview = !FrameState.worldFrame;
        p.remote = look != Looks.LOCAL;
        p.time = UiClock.nowSeconds();
        p.light = brightness(light);
        Recorder rec = Recorder.obtain();
        Brush b = BRUSH.begin(rec, style, p.time);
        if (ctx != null && ctx.isFirstPerson()) {
            b.scale(type.firstPersonScale);
        }
        if (type.diagonal) {
            // Along the sprite's diagonal, like the item it replaces.
            b.rotZ((float) (-Math.PI / 4));
        }
        if (look == Looks.LOCAL) {
            b.scale(type.size());
        }
        b.translate(style.offsetX, style.offsetY, style.offsetZ);
        b.scale(style.scale);
        c.draw(b, p);
        rec.submit(queue, matrices);
        matrices.pop();
        return true;
    }

    /**
     * Your own weapon without a cosmetic: pushes the matrices and scales them around the grip, so
     * vanilla draws the item bigger or smaller in the same hand position. Returns true when it
     * pushed; the caller pops after drawing.
     */
    public static boolean pushSize(int entityId, ItemStack stack, ItemRenderState itemState, MatrixStack matrices) {
        WeaponType type = WeaponType.of(stack);
        if (type == null || Looks.of(entityId) != Looks.LOCAL) {
            return false;
        }
        float size = type.size();
        if (size == 1f) {
            return false;
        }
        PIVOT_MATRICES.push();
        PIVOT_MATRICES.loadIdentity();
        applyDisplay(itemState, PIVOT_MATRICES);
        PIVOT_MATRICES.peek().getPositionMatrix().transformPosition(type.gripX, type.gripY, type.gripZ, PIVOT);
        PIVOT_MATRICES.pop();
        matrices.push();
        matrices.translate(PIVOT.x, PIVOT.y, PIVOT.z);
        matrices.scale(size, size, size);
        matrices.translate(-PIVOT.x, -PIVOT.y, -PIVOT.z);
        return true;
    }

    /** Moves from where vanilla renders the item state into its model space. */
    private static void applyDisplay(ItemRenderState itemState, MatrixStack matrices) {
        ItemRenderStateAccessor state = (ItemRenderStateAccessor) itemState;
        ItemDisplayContext ctx = state.vv$displayContext();
        if (state.vv$layerCount() > 0) {
            Transformation t = ((LayerRenderStateAccessor) state.vv$layers()[0]).vv$transform();
            t.apply(ctx != null && ctx.isLeftHand(), matrices.peek());
        } else {
            matrices.translate(-0.5f, -0.5f, -0.5f);
        }
    }

    /** The first weapon type with a cosmetic on, or null. */
    static WeaponType firstEquipped() {
        for (WeaponType t : WeaponType.values()) {
            if (Looks.LOCAL.equipped(t.slot()) != null) {
                return t;
            }
        }
        return null;
    }

    /**
     * Wardrobe preview: puts a weapon of the wanted type in the main hand when none is held. With no
     * type wanted, it keeps a held weapon that has a cosmetic, or shows the first type that has one.
     */
    public static void previewHold(ArmedEntityRenderState state, LivingEntity entity, WeaponType wanted) {
        boolean right = state.mainArm != Arm.LEFT;
        ItemStack held = right ? state.rightHandItem : state.leftHandItem;
        WeaponType holding = WeaponType.of(held);
        WeaponType type = wanted;
        if (type == null) {
            if (holding != null && Looks.LOCAL.equipped(holding.slot()) != null) {
                return;
            }
            type = firstEquipped();
        }
        if (type == null || type == holding) {
            return;
        }
        ItemStack shown = PREVIEW.computeIfAbsent(type, t -> new ItemStack(t.example()));
        var models = MinecraftClient.getInstance().getItemModelManager();
        if (right) {
            state.rightHandItem = shown;
            models.updateForLivingEntity(state.rightHandItemState, shown, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
            state.rightArmPose = BipedEntityModel.ArmPose.ITEM;
        } else {
            state.leftHandItem = shown;
            models.updateForLivingEntity(state.leftHandItemState, shown, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity);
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
