package dev.voidvisuals.module.impl.utility;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Category;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.setting.BooleanSetting;
import dev.voidvisuals.setting.NumberSetting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;

/**
 * Joins the last server again after a kick, a lost connection or a failed connect.
 *
 * <p>The trigger is vanilla's {@link DisconnectedScreen}. Leaving on purpose (Disconnect, Cancel while
 * connecting, quitting) goes to a menu instead, and reaching a menu forgets the server, so those never
 * reconnect. Waiting is a client tick counter. A new attempt can only start from the disconnected
 * screen, which only appears once the previous attempt has ended, so attempts never overlap.
 */
public final class AutoReconnect extends Module {
    private static final int TICKS_PER_SECOND = 20;

    private final NumberSetting delay = addSetting(new NumberSetting("Delay", "Seconds to wait before each attempt", 5, 1, 60, 1)
            .suffix("s"));
    private final NumberSetting maxAttempts = addSetting(new NumberSetting("Max Attempts",
            "Give up after this many failed attempts in a row", 0, 0, 100, 1).zeroLabel("Unlimited"));
    private final BooleanSetting countdown = addSetting(new BooleanSetting("Show Countdown",
            "Show the time left and the attempt number on the disconnect screen", true));

    /** The server of the current session or connection attempt; null once back in a menu. */
    private ServerAddress address;
    private ServerInfo server;

    /** Attempts started since the last successful join. */
    private int attempts;
    /** Ticks until the next attempt; only counts while {@link #waiting}. */
    private int ticksLeft;
    private boolean waiting;
    private boolean gaveUp;
    /** True while this module itself is starting a connection. */
    private boolean connecting;
    /** The disconnected screen already dealt with, so each one starts at most one countdown. */
    private Screen handled;

    public AutoReconnect() {
        super("Auto Reconnect", "Rejoins the server after a kick or lost connection", Category.UTILITY);
    }

    /** Registers the tick and screen listeners. Module.onTick only runs in a world, so it can't be used here. */
    public void init() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof DisconnectedScreen) {
                addControls(screen);
            }
        });
    }

    /** Called by ConnectScreenMixin whenever the game starts connecting to a server. */
    public void onConnect(ServerAddress newAddress, ServerInfo newServer, boolean transfer) {
        if (transfer) {
            // A server moved us to another one. Those usually refuse direct joins, so keep the first address.
            return;
        }
        address = newAddress;
        server = newServer;
        if (!connecting) {
            // The player picked a server: start counting from zero.
            attempts = 0;
        }
    }

    @Override
    protected void onDisable() {
        waiting = false;
        gaveUp = false;
        attempts = 0;
    }

    private void tick(MinecraftClient client) {
        Screen screen = client.currentScreen;
        if (client.world != null && client.player != null) {
            if (client.isInSingleplayer()) {
                forget();
            } else if (!(screen instanceof LevelLoadingScreen)) {
                // Fully in the world: the join worked.
                stop();
            }
            return;
        }
        if (screen instanceof TitleScreen || screen instanceof MultiplayerScreen) {
            forget();
            return;
        }
        if (!(screen instanceof DisconnectedScreen)) {
            // Connecting, or the player opened something else from the disconnected screen.
            waiting = false;
            return;
        }
        if (!isEnabled() || server == null) {
            return;
        }
        if (screen != handled) {
            handled = screen;
            int max = (int) Math.round(maxAttempts.get());
            gaveUp = max > 0 && attempts >= max;
            waiting = !gaveUp;
            ticksLeft = (int) Math.round(delay.get() * TICKS_PER_SECOND);
        } else if (waiting && --ticksLeft <= 0) {
            reconnect(client);
        }
    }

    private void reconnect(MinecraftClient client) {
        waiting = false;
        attempts++;
        VoidVisuals.LOGGER.info("Auto Reconnect: attempt {}", attempts);
        connecting = true;
        try {
            ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), client, address, server, false, null);
        } finally {
            connecting = false;
        }
    }

    private void stop() {
        waiting = false;
        gaveUp = false;
        attempts = 0;
        handled = null;
    }

    /** Called when leaving on purpose: no reconnecting to this server. */
    public void forget() {
        stop();
        address = null;
        server = null;
    }

    // ------------------------------------------------------------------ disconnected screen

    private void addControls(Screen screen) {
        ButtonWidget cancel = ButtonWidget.builder(Text.literal("Cancel"), button -> waiting = false)
                .size(200, 20).build();
        cancel.visible = false;
        Screens.getButtons(screen).add(cancel);
        // Placed every frame, because resizing the window moves vanilla's buttons without a new init.
        ScreenEvents.beforeRender(screen).register((s, context, mouseX, mouseY, delta) -> {
            cancel.visible = waiting && s == handled;
            int bottom = 0;
            for (ClickableWidget widget : Screens.getButtons(s)) {
                if (widget != cancel && widget instanceof ButtonWidget) {
                    bottom = Math.max(bottom, widget.getBottom());
                }
            }
            cancel.setPosition((s.width - cancel.getWidth()) / 2, Math.min(bottom + 24, s.height - 22));
        });
        ScreenEvents.afterRender(screen).register((s, context, mouseX, mouseY, delta) -> drawStatus(s, context, cancel.getY() - 14));
    }

    private void drawStatus(Screen screen, DrawContext context, int y) {
        if (!countdown.get() || screen != handled) {
            return;
        }
        String text;
        if (waiting) {
            int seconds = (ticksLeft + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND;
            text = "Reconnecting in " + seconds + "s... attempt " + (attempts + 1);
        } else if (gaveUp) {
            text = "Gave up after " + attempts + (attempts == 1 ? " attempt" : " attempts");
        } else {
            return;
        }
        context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, text, screen.width / 2, y, 0xFFFFFFFF);
    }
}
