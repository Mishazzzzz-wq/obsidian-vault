package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.ActionSetting;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

import java.util.List;

/**
 * First-person swing speed and item position. Changes only how your hand animation looks: attack
 * timing and cooldowns are untouched.
 */
public final class ItemView extends Module {
    private final NumberSetting swingSpeed = addSetting(new NumberSetting("Swing Speed", "Hand swing animation speed", 1, 0.25, 2.5, 0.05).suffix("x"));
    private final NumberSetting posX = addSetting(new NumberSetting("X", "Move items sideways", 0, -1, 1, 0.01));
    private final NumberSetting posY = addSetting(new NumberSetting("Y", "Move items up / down", 0, -1, 1, 0.01));
    private final NumberSetting posZ = addSetting(new NumberSetting("Z", "Move items toward / away", 0, -1, 1, 0.01));
    private final NumberSetting scale = addSetting(new NumberSetting("Scale", "Item size", 1, 0.3, 1.6, 0.01).suffix("x"));
    private final NumberSetting rotX = addSetting(new NumberSetting("Rotate X", "Tilt forward / back", 0, -180, 180, 1).suffix("°"));
    private final NumberSetting rotY = addSetting(new NumberSetting("Rotate Y", "Turn left / right", 0, -180, 180, 1).suffix("°"));
    private final NumberSetting rotZ = addSetting(new NumberSetting("Rotate Z", "Roll", 0, -180, 180, 1).suffix("°"));
    private final BooleanSetting offHand = addSetting(new BooleanSetting("Apply to Off Hand", "Mirror the offsets onto the off hand", true));
    private final BooleanSetting noEquipDip = addSetting(new BooleanSetting("No Equip Dip", "Skip the dip when switching items", false));
    private final ActionSetting preset = addSetting(new ActionSetting("Preset", "Load a ready-made layout",
            List.of("Default", "Low Sword", "1.7 Style"), "Apply", this::applyPreset));

    public ItemView() {
        super("Item View", "Swing speed and first-person item position", Category.VISUALS);
    }

    public int swingDuration(int vanilla) {
        return Math.max(1, Math.round(vanilla / swingSpeed.get().floatValue()));
    }

    public boolean noEquipDip() {
        return noEquipDip.get();
    }

    /** Moves and turns the hand; called right after vanilla's first push in renderFirstPersonItem. */
    public void transform(MatrixStack matrices, boolean mainHand, boolean rightArm) {
        if (!mainHand && !offHand.get()) {
            return;
        }
        float side = rightArm ? 1f : -1f;
        matrices.translate(posX.get().floatValue() * side, posY.get().floatValue(), posZ.get().floatValue());
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rotX.get().floatValue()));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotY.get().floatValue() * side));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rotZ.get().floatValue() * side));
    }

    /** Scales the held item around its own origin (not the camera). */
    public void scaleItem(MatrixStack matrices, boolean mainHand) {
        if (!mainHand && !offHand.get()) {
            return;
        }
        float s = scale.get().floatValue();
        matrices.scale(s, s, s);
    }

    private void applyPreset(int index) {
        switch (index) {
            case 1 -> set(0, -0.12, -0.04, 0.9, 0, 0, 0, 1, false);
            case 2 -> set(0.02, -0.04, 0.06, 0.92, 0, 6, 0, 0.85, true);
            default -> set(0, 0, 0, 1, 0, 0, 0, 1, false);
        }
    }

    private void set(double x, double y, double z, double s, double rx, double ry, double rz, double swing, boolean dip) {
        posX.set(x);
        posY.set(y);
        posZ.set(z);
        scale.set(s);
        rotX.set(rx);
        rotY.set(ry);
        rotZ.set(rz);
        swingSpeed.set(swing);
        noEquipDip.set(dip);
    }
}
