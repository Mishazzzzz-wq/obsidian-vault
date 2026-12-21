package dev.voidvisuals.input;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.config.ConfigManager;
import dev.voidvisuals.config.SavedConfigs;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.setting.KeybindSetting;
import dev.voidvisuals.ui.VVScreen;
import net.minecraft.client.MinecraftClient;

/**
 * Global key presses while no screen is open: the menu key, saved-config load keys and module
 * keybinds (e.g. the Shockwave trigger). Keys are only read locally; no packets are involved.
 */
public final class KeyHandler {
    private KeyHandler() {
    }

    /** @return true if the key opened the menu and should not reach vanilla. */
    public static boolean onKeyPress(int key) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (VoidVisuals.config() == null || client.currentScreen != null || client.getOverlay() != null
                || key == KeybindSetting.UNBOUND) {
            return false;
        }
        if (key == VoidVisuals.config().ui().menuKey.get()) {
            client.setScreen(VoidVisuals.config().ui().menuStyle.get().equals("Panels")
                    ? new dev.voidvisuals.ui.PanelScreen() : new VVScreen());
            return true;
        }
        for (SavedConfigs.Entry entry : VoidVisuals.config().saved().entries()) {
            if (entry.key() == key) {
                ConfigManager.applyModules(VoidVisuals.modules(), entry.modules());
                VoidVisuals.config().markDirty();
                Notifications.push("Loaded config “" + entry.name() + "”");
                break;
            }
        }
        if (client.world != null) {
            // Each freecam has its own toggle key; turning one on turns the other off.
            for (dev.voidvisuals.module.impl.utility.Freecam cam : new dev.voidvisuals.module.impl.utility.Freecam[]{
                    dev.voidvisuals.module.Modules.FREECAM, dev.voidvisuals.module.Modules.NOCLIP_FREECAM}) {
                // In Freecam Mod engine the mod's own key binding (set to this key) toggles it.
                if (cam.toggleKey.isBound() && key == cam.toggleKey.get() && !cam.usesMod()) {
                    cam.toggle();
                    return true;
                }
            }
            dev.voidvisuals.module.impl.utility.Freecam on = dev.voidvisuals.module.impl.utility.Freecam.get();
            if (on != null) {
                on.key(key);
            }
            VoidVisuals.modules().onKey(key);
        }
        return false;
    }
}
