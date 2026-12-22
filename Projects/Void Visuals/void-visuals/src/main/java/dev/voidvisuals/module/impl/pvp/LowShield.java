package dev.voidvisuals.module.impl.pvp;

import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.NumberSetting;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;

/** Lowers the first-person shield and moves off-hand items so they cover less of the screen. */
public final class LowShield extends Module {
    private final NumberSetting shieldHeight = addSetting(new NumberSetting("Shield Height", "Lower the shield", 0.15, 0, 0.5, 0.01));
    private final NumberSetting offhandHeight = addSetting(new NumberSetting("Off Hand Height", "Lower any off-hand item", 0.0, -0.2, 0.5, 0.01));
    private final NumberSetting offhandX = addSetting(new NumberSetting("Off Hand X", "Move off-hand items outward", 0.0, -0.3, 0.3, 0.01));

    public LowShield() {
        super("Low Shield", "Lower shield and off-hand item offsets", Category.PVP, true);
    }

    /** Called right after vanilla's first push in renderFirstPersonItem. */
    public void transform(MatrixStack matrices, ItemStack item, boolean mainHand, boolean rightArm) {
        float side = rightArm ? 1f : -1f;
        if (!item.isEmpty() && item.getItem() instanceof ShieldItem) {
            matrices.translate(0f, -shieldHeight.get().floatValue(), 0f);
        }
        if (!mainHand) {
            matrices.translate(offhandX.get().floatValue() * side, -offhandHeight.get().floatValue(), 0f);
        }
    }
}
