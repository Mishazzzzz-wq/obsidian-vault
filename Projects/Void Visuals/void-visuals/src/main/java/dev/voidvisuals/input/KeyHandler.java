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
            dev.voidvisuals.module.impl.utility.Freecam cam = dev.voidvisuals.module.Modules.FREECAM;
            if (cam.toggleKey.isBound() && key == cam.toggleKey.get()) {
                cam.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.pvp.AttackAura aura = dev.voidvisuals.module.Modules.ATTACK_AURA;
            if (aura.toggleKey.isBound() && key == aura.toggleKey.get()) {
                aura.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.utility.AutoMiner miner = dev.voidvisuals.module.Modules.AUTO_MINER;
            if (miner.toggleKey.isBound() && key == miner.toggleKey.get()) {
                miner.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.utility.BaseHunter hunter = dev.voidvisuals.module.Modules.BASE_HUNTER;
            if (hunter.toggleKey.isBound() && key == hunter.toggleKey.get()) {
                hunter.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.utility.SchematicBuilder builder = dev.voidvisuals.module.Modules.SCHEMATIC_BUILDER;
            if (builder.toggleKey.isBound() && key == builder.toggleKey.get()) {
                builder.toggle();
                return true;
            }
            if (builder.placeKey.isBound() && key == builder.placeKey.get()) {
                builder.placeHere();
                return true;
            }
            dev.voidvisuals.module.impl.visuals.Tracers tracers = dev.voidvisuals.module.Modules.TRACERS;
            if (tracers.toggleKey.isBound() && key == tracers.toggleKey.get()) {
                tracers.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.visuals.Nametags tags = dev.voidvisuals.module.Modules.NAMETAGS;
            if (tags.toggleKey.isBound() && key == tags.toggleKey.get()) {
                tags.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.pvp.AutoTotem totem = dev.voidvisuals.module.Modules.AUTO_TOTEM;
            if (totem.toggleKey.isBound() && key == totem.toggleKey.get()) {
                totem.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.pvp.FastCrystal crystal = dev.voidvisuals.module.Modules.FAST_CRYSTAL;
            if (crystal.toggleKey.isBound() && key == crystal.toggleKey.get()) {
                crystal.toggle();
                return true;
            }
            dev.voidvisuals.module.impl.pvp.AutoAnchor anchor = dev.voidvisuals.module.Modules.AUTO_ANCHOR;
            if (anchor.toggleKey.isBound() && key == anchor.toggleKey.get()) {
                anchor.toggle();
                return true;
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
