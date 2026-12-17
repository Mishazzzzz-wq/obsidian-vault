package dev.voidvisuals.module.impl.visuals;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.cosmetic.CosmeticRenderer;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.setting.TextSetting;
import org.lwjgl.glfw.GLFW;

/**
 * Master switch for the wardrobe (hats, capes, wings, back items, auras, halos, pets, masks) and
 * the emote wheel. Pick cosmetics on the Cosmetics page. They are drawn on your client only, unless
 * Sync is on: then your look and emotes go to the cosmetics server you set (your UUID and cosmetic
 * choices only), and you see other Void Visuals users' looks from it. Nothing goes to the Minecraft
 * server either way.
 */
public final class Cosmetics extends Module {
    public final KeybindSetting emoteKey = addSetting(new KeybindSetting("Emote Wheel Key",
            "Hold to open the emote wheel", GLFW.GLFW_KEY_B));
    public final BooleanSetting sync = addSetting(new BooleanSetting("Sync",
            "Share your look and emotes with other Void Visuals users through a cosmetics server, and see theirs. "
                    + "Sends only your UUID and cosmetic choices.", false));
    public final TextSetting server = addSetting(new TextSetting("Server URL",
            "Cosmetics server address, e.g. http://your-host:8787 (see server/README.md)",
            "http://localhost:8787", 200).visibleWhen(sync::get));

    public Cosmetics() {
        super("Cosmetics", "Your wardrobe and emotes, optionally synced with other mod users", Category.VISUALS, true);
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
