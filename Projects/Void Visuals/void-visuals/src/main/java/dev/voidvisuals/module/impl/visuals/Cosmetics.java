package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.cosmetic.CosmeticRenderer;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.KeybindSetting;
import org.lwjgl.glfw.GLFW;

/**
 * Master switch for the wardrobe (hats, capes, wings, back items, auras, halos, pets, masks) and
 * the emote wheel. Pick cosmetics on the Cosmetics page. Only you see them: they are drawn locally
 * and never sent anywhere.
 */
public final class Cosmetics extends Module {
    public final KeybindSetting emoteKey = addSetting(new KeybindSetting("Emote Wheel Key",
            "Hold to open the emote wheel", GLFW.GLFW_KEY_B));

    public Cosmetics() {
        super("Cosmetics", "Your wardrobe and emotes (only you see them)", Category.VISUALS, true);
        VoidVisuals.events().subscribe(Events.WorldRender.class, e -> {
            if (isEnabled()) {
                CosmeticRenderer.renderWorld(e.draw);
            }
        });
    }

    @Override
    public void onKeyPressed(int key) {
        if (key == emoteKey.get() && key != GLFW.GLFW_KEY_UNKNOWN) {
            dev.voidvisuals.cosmetic.Emotes.openWheel();
        }
    }
}
