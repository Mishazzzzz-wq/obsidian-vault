package dev.voidvisuals.cosmetic;

import dev.voidvisuals.character.CharacterModel;
import dev.voidvisuals.character.CharacterRenderer;
import dev.voidvisuals.render.FrameState;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;

/**
 * Draws a player's character and cosmetics as a feature of the player renderer, so everything is
 * attached to the posed model: the matrix stack already holds the entity transform (yaw, sneak
 * offset, swimming, elytra, sleeping, riding, scale), and the model parts hold this frame's angles
 * (vanilla calls setAngles right before the features run). Hats, halos and masks follow the head
 * part, capes, wings and back items follow the body part, and auras and characters follow the root.
 *
 * <p>Pose space for cosmetics is +Y up, +Z forward, +X to the player's left, in blocks. Model space
 * is the same with Y and Z flipped, so every anchor ends with {@code scale(1, -1, -1)}.
 */
public final class CosmeticFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    /** Height of the model origin above the feet, in model units (vanilla translates by -1.501). */
    private static final float MODEL_ORIGIN = 1.501f;
    /** Vanilla's cape offset over a chestplate, in blocks (up and back). */
    private static final float CHESTPLATE_UP = 0.053125f;
    private static final float CHESTPLATE_BACK = 0.06875f;
    /** Room for the vanilla cape (one pixel thick, plus its swing) behind back items. */
    private static final float VANILLA_CAPE_DEPTH = 0.08f;
    private static final Brush BRUSH = new Brush();
    private static final Pose POSE = new Pose();
    /** Smoothed cape swing per entity id. */
    private static final Int2ObjectOpenHashMap<float[]> SWING = new Int2ObjectOpenHashMap<>();
    private static float lastPrune;

    public CosmeticFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
                       float limbAngle, float limbDistance) {
        if (state.invisible || state.spectator) {
            return;
        }
        Look look = Looks.of(state.id);
        if (look == null) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        boolean preview = !FrameState.worldFrame;
        PlayerEntityModel model = getContextModel();
        Pose p = pose(client, state, preview);
        p.remote = look != Looks.LOCAL;

        ItemStack chest = state.equippedChestStack;
        // Like the vanilla cape: an elytra replaces the cape, and a chestplate pushes back items out.
        boolean elytra = chest != null && chest.contains(DataComponentTypes.GLIDER);
        CharacterModel character = look.character();
        if (character != null) {
            matrices.push();
            toRoot(matrices, model);
            Recorder rec = Recorder.obtain();
            CharacterRenderer.drawCharacter(rec, character, look.characterPrefs(character), model, light, p.time, p.capeSwing, elytra);
            rec.submit(queue, matrices);
            matrices.pop();
        }

        boolean chestplate = !elytra && wearsChestplate(chest);
        // The account's own cape stays when no cosmetic cape is worn: back items go over it.
        boolean vanillaCape = !elytra && character == null && look.equipped(Slot.CAPES) == null
                && state.capeVisible && state.skinTextures != null && state.skinTextures.cape() != null;
        for (Slot slot : Slot.values()) {
            // Pets roam the world on their own; weapons replace the held sword (WeaponRenderer).
            if (!slot.equippable() || slot == Slot.PETS || slot == Slot.WEAPONS || (elytra && slot == Slot.CAPES)) {
                continue;
            }
            Cosmetic c = look.equipped(slot);
            if (c == null) {
                continue;
            }
            Style style = look.style(c);
            matrices.push();
            anchor(matrices, model, c.anchor());
            if (chestplate && (slot == Slot.CAPES || slot == Slot.WINGS || slot == Slot.BACK)) {
                matrices.translate(0f, CHESTPLATE_UP, -CHESTPLATE_BACK);
            }
            if (vanillaCape && slot == Slot.BACK) {
                matrices.translate(0f, 0f, -VANILLA_CAPE_DEPTH);
            }
            Recorder rec = Recorder.obtain();
            Brush b = BRUSH.begin(rec, style, p.time);
            b.translate(style.offsetX, style.offsetY, style.offsetZ);
            b.scale(style.scale);
            c.draw(b, p);
            rec.submit(queue, matrices);
            matrices.pop();
        }
    }

    private static boolean wearsChestplate(ItemStack chest) {
        if (chest == null || chest.isEmpty()) {
            return false;
        }
        var equippable = chest.get(DataComponentTypes.EQUIPPABLE);
        return equippable != null && equippable.slot() == EquipmentSlot.CHEST && equippable.assetId().isPresent();
    }

    /** Moves the matrices from model space to the anchor's pose space. */
    private static void anchor(MatrixStack m, PlayerEntityModel model, Anchor anchor) {
        ModelPart root = model.getRootPart();
        switch (anchor) {
            case HEAD -> {
                root.applyTransform(m);
                model.head.applyTransform(m);
                m.scale(1f, -1f, -1f);
            }
            case BODY -> {
                root.applyTransform(m);
                model.body.applyTransform(m);
                m.scale(1f, -1f, -1f);
            }
            case FEET, WORLD, HAND -> toRoot(m, model);
        }
    }

    /** Pose space with the origin at the feet, turned and tilted with the whole model. */
    private static void toRoot(MatrixStack m, PlayerEntityModel model) {
        model.getRootPart().applyTransform(m);
        m.translate(0f, MODEL_ORIGIN, 0f);
        m.scale(1f, -1f, -1f);
    }

    /** Builds the animation inputs (time, speed, lift, cape swing) for this player and frame. */
    private static Pose pose(MinecraftClient client, PlayerEntityRenderState state, boolean preview) {
        Pose p = POSE;
        p.preview = preview;
        p.time = state.age / 20f;
        p.sneaking = state.isInSneakingPose;
        if (preview) {
            p.time = dev.voidvisuals.ui.anim.UiClock.nowSeconds();
            p.speed = 0f;
            p.lift = 0f;
            p.capeSwing = 8f + 3f * (float) Math.sin(p.time * 1.3f);
            return p;
        }
        Entity e = client.world == null ? null : client.world.getEntityById(state.id);
        float forward = 0f;
        if (e != null) {
            // Position change per tick works for every player (other players' velocity is not synced).
            double dx = e.getX() - e.lastX;
            double dz = e.getZ() - e.lastZ;
            double yaw = Math.toRadians(state.bodyYaw);
            p.speed = (float) Math.sqrt(dx * dx + dz * dz);
            p.lift = (float) (e.getY() - e.lastY);
            forward = (float) (dx * -Math.sin(yaw) + dz * Math.cos(yaw));
        } else {
            p.speed = 0f;
            p.lift = 0f;
        }
        // Cape swing follows forward speed, like vanilla's cape, smoothed per player.
        float target = MathHelper.clamp(6f + Math.max(0f, forward) * 220f + Math.max(0f, -p.lift) * 60f, 6f, 85f);
        if (state.isInSneakingPose) {
            target += 20f;
        }
        float now = dev.voidvisuals.ui.anim.UiClock.nowSeconds();
        float[] s = SWING.computeIfAbsent(state.id, k -> new float[]{6f, now});
        float dt = Math.min(0.1f, Math.max(0f, now - s[1]));
        s[0] += (target - s[0]) * (1f - (float) Math.exp(-dt * 8f));
        s[1] = now;
        p.capeSwing = s[0];
        if (now - lastPrune > 30f) {
            lastPrune = now;
            SWING.int2ObjectEntrySet().removeIf(en -> now - en.getValue()[1] > 30f);
        }
        return p;
    }
}
