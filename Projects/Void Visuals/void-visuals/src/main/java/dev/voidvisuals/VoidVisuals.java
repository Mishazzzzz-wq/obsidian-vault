package dev.voidvisuals;

import dev.voidvisuals.config.ConfigManager;
import dev.voidvisuals.event.EventBus;
import dev.voidvisuals.event.Events;
import dev.voidvisuals.hud.Notifications;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.module.ModuleManager;
import dev.voidvisuals.render.VVPipelines;
import dev.voidvisuals.render.world.GlowParticles;
import dev.voidvisuals.render.world.Shockwaves;
import dev.voidvisuals.render.world.WorldRenderHub;
import dev.voidvisuals.util.CombatTracker;
import dev.voidvisuals.setting.Setting;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Core singleton: owns the module registry, the event bus and config persistence. */
public final class VoidVisuals {
    public static final String MOD_ID = "voidvisuals";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final EventBus EVENTS = new EventBus();
    private static ModuleManager modules;
    private static ConfigManager config;

    private VoidVisuals() {
    }

    public static void init() {
        VVPipelines.init();
        config = new ConfigManager();
        modules = new ModuleManager();
        modules.registerAll();
        config.loadAll(modules);
        // Install autosave hooks after loading so the initial load doesn't schedule a rewrite.
        Setting.setGlobalChangeHook(config::markDirty);
        Module.setToggleHook(config::markDirty);

        WorldRenderHub.init();
        CombatTracker.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world != null) {
                CombatTracker.tick();
                GlowParticles.tick();
                Shockwaves.tick();
                modules.tick();
                EVENTS.post(Events.Tick.INSTANCE);
            }
            else {
                GlowParticles.clear();
                Shockwaves.clear();
            }
            config.tick(modules);
            devOpenMenu(client);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> config.saveNow(modules));
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "overlay"), (context, tickCounter) -> {
            Events.HudRender event = Events.HudRender.INSTANCE;
            event.context = context;
            event.tickDelta = tickCounter.getTickProgress(false);
            EVENTS.post(event);
            event.context = null;
            if (!(net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof dev.voidvisuals.ui.VVScreen)) {
                Notifications.render(context);
            }
        });
        LOGGER.info("Void Visuals initialized with {} modules", modules.all().size());
    }

    private static boolean devMenuOpened;

    /** Dev-only: with -Dvoidvisuals.devOpenMenu=SECTION the menu opens on the title screen once. */
    private static void devOpenMenu(net.minecraft.client.MinecraftClient client) {
        String section = System.getProperty("voidvisuals.devOpenMenu");
        if (section == null || devMenuOpened || !(client.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen)) {
            return;
        }
        devMenuOpened = true;
        config.ui().lastSection = section;
        client.setScreen(new dev.voidvisuals.ui.VVScreen());
    }

    public static ModuleManager modules() {
        return modules;
    }

    public static ConfigManager config() {
        return config;
    }

    public static EventBus events() {
        return EVENTS;
    }

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }
}
