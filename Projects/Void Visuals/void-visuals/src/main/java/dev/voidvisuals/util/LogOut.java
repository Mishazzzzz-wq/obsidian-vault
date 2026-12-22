package dev.voidvisuals.util;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.text.Text;

/** Leaves the world for a module and says why on the screen that follows. */
public final class LogOut {
    private LogOut() {
    }

    public static void leave(MinecraftClient client, String title, String reason) {
        VoidVisuals.LOGGER.info("{}: {}", title, reason);
        // After this tick: leaving takes the world away from whatever still runs in it.
        client.send(() -> {
            if (client.world == null) {
                return;
            }
            Modules.AUTO_RECONNECT.forget();
            client.world.disconnect(Text.literal(reason));
            client.disconnect(new DisconnectedScreen(new MultiplayerScreen(new TitleScreen()), Text.literal(title), Text.literal(reason)), false);
        });
    }
}
