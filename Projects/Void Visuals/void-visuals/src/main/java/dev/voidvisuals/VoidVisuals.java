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
    /** The internal id. It stays "voidvisuals" so saved settings, share codes and the cosmetics server keep working. */
    public static final String MOD_ID = "voidvisuals";
    /** The name players see. */
    public static final String NAME = "Dune Client";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    /** Release name shown in the UI ("v1"): the build metadata of the mod version "1.0.0+v1". */
    public static final String VERSION = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(MOD_ID)
            .map(c -> c.getMetadata().getVersion().getFriendlyString())
            .map(v -> v.indexOf('+') >= 0 ? v.substring(v.indexOf('+') + 1) : v).orElse("v1");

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
        dev.voidvisuals.character.CharacterRenderer.init();
        dev.voidvisuals.sync.CosmeticSync.init();
        // Characters and cosmetics are drawn on the posed player model, for every player renderer.
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (type, renderer, helper, context) -> {
                    if (renderer instanceof net.minecraft.client.render.entity.PlayerEntityRenderer<?> player) {
                        helper.register(new dev.voidvisuals.cosmetic.CosmeticFeature(player));
                    }
                });
        // A worn cosmetic cape (or a character) replaces the vanilla cape instead of clipping into it.
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRenderEvents.ALLOW_CAPE_RENDER.register(state -> {
            dev.voidvisuals.cosmetic.Look look = dev.voidvisuals.cosmetic.Looks.of(state.id);
            return look == null || (look.character() == null
                    && look.equipped(dev.voidvisuals.cosmetic.Slot.CAPES) == null);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> dev.voidvisuals.nameswitch.Nameswitch.get().tick());
        CombatTracker.init();
        dev.voidvisuals.module.Modules.AUTO_RECONNECT.init();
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
            dev.voidvisuals.cosmetic.Wardrobe.get().tick();
            dev.voidvisuals.cosmetic.Emotes.tick(client.player);
            dev.voidvisuals.sync.CosmeticSync.get().tick(client);
            devBench(client);
            devScales(client);
            devCosmeticCycle();
            devEmote(client);
            devOpenMenu(client);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            config.saveNow(modules);
            dev.voidvisuals.cosmetic.Wardrobe.get().save();
        });
        HudElementRegistry.addLast(Identifier.of(MOD_ID, "overlay"), (context, tickCounter) -> {
            Events.HudRender event = Events.HudRender.INSTANCE;
            event.context = context;
            event.tickDelta = tickCounter.getTickProgress(false);
            EVENTS.post(event);
            event.context = null;
            if (!(net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof dev.voidvisuals.ui.VVScreen)) {
                Notifications.render(context);
            }
            dev.voidvisuals.perf.Perf.frame();
            dev.voidvisuals.perf.Perf.render(context);
        });
        LOGGER.info(NAME + " initialized with {} modules", modules.all().size());
    }

    private static boolean devMenuOpened;
    private static boolean devWorldStarted;

    private static boolean benchStartupLogged;
    private static long benchStart = -1L;
    private static int benchFrames;
    private static long benchFpsSum;

    /** Dev-only: with -Dvoidvisuals.devBench, logs startup time, then FPS and RAM in the world. */
    private static void devBench(net.minecraft.client.MinecraftClient client) {
        if (System.getProperty("voidvisuals.devBench") == null) {
            return;
        }
        if (!benchStartupLogged && client.getOverlay() == null) {
            benchStartupLogged = true;
            long start = java.lang.management.ManagementFactory.getRuntimeMXBean().getStartTime();
            LOGGER.info("VVBENCH startup_ms={}", System.currentTimeMillis() - start);
        }
        if (!devMenuOpened || client.player == null) {
            return;
        }
        if (benchStart < 0) {
            benchStart = System.currentTimeMillis();
            return;
        }
        long t = System.currentTimeMillis() - benchStart;
        // Warm up 8 s, then sample once per second for 20 s.
        if (t > 8000 && t <= 28000 && client.player.age % 20 == 0) {
            benchFrames++;
            benchFpsSum += client.getCurrentFps();
        }
        if (t > 28000 && benchFrames > 0) {
            Runtime rt = Runtime.getRuntime();
            System.gc();
            long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
            LOGGER.info("VVBENCH fps_avg={} samples={} heap_used_mb={}", benchFpsSum / (double) benchFrames, benchFrames, used);
            benchFrames = -1_000_000;
        }
    }

    private static int devCycleTicks;
    private static int devCycleIndex;

    private static int devEmoteTicks;

    /** Dev-only: with -Dvoidvisuals.devEmote=NAME the emote is played every 5 seconds in a world. */
    private static void devEmote(net.minecraft.client.MinecraftClient client) {
        String name = System.getProperty("voidvisuals.devEmote");
        if (name == null || client.player == null || ++devEmoteTicks % 100 != 0) {
            return;
        }
        dev.voidvisuals.cosmetic.Emotes.Emote e = dev.voidvisuals.cosmetic.Emotes.Emote.byName(name);
        if (e != null) {
            dev.voidvisuals.cosmetic.Emotes.play(e);
            LOGGER.info("VVEMOTE {}", name);
        }
    }

    /**
     * Dev-only: with -Dvoidvisuals.devCosmeticCycle=TICKS every cosmetic is worn alone in turn, each
     * for TICKS ticks, and logged as "VVCOSMETIC id" (for one-by-one placement checks).
     */
    private static void devCosmeticCycle() {
        String every = System.getProperty("voidvisuals.devCosmeticCycle");
        if (every == null || !devMenuOpened) {
            return;
        }
        // "TICKS" cycles every slot, "TICKS:SLOT" (e.g. 60:WEAPONS) only that one.
        String only = every.contains(":") ? every.substring(every.indexOf(':') + 1) : null;
        int period = Integer.parseInt(only == null ? every : every.substring(0, every.indexOf(':')));
        if (devCycleTicks++ % period != 0) {
            return;
        }
        java.util.List<dev.voidvisuals.cosmetic.Cosmetic> all = new java.util.ArrayList<>();
        for (dev.voidvisuals.cosmetic.Slot slot : dev.voidvisuals.cosmetic.Slot.values()) {
            if (slot.equippable() && (only == null || slot.name().equals(only))) {
                all.addAll(dev.voidvisuals.cosmetic.CosmeticRegistry.inSlot(slot));
            }
        }
        dev.voidvisuals.cosmetic.Wardrobe w = dev.voidvisuals.cosmetic.Wardrobe.get();
        for (dev.voidvisuals.cosmetic.Slot slot : dev.voidvisuals.cosmetic.Slot.values()) {
            if (slot.equippable()) {
                w.unequip(slot);
            }
        }
        if (devCycleIndex >= all.size()) {
            LOGGER.info("VVCOSMETIC done");
            return;
        }
        dev.voidvisuals.cosmetic.Cosmetic c = all.get(devCycleIndex++);
        w.toggle(c);
        LOGGER.info("VVCOSMETIC {} {}", c.id(), devCycleIndex);
    }

    private static int devScaleTicks;

    /** Dev-only: with -Dvoidvisuals.devScales=1,2,3,4,0 the GUI scale steps through the list every 80 ticks. */
    private static void devScales(net.minecraft.client.MinecraftClient client) {
        String list = System.getProperty("voidvisuals.devScales");
        if (list == null || !devMenuOpened) {
            return;
        }
        String[] scales = list.split(",");
        int step = devScaleTicks++ / 80;
        if (devScaleTicks % 80 != 1 || step >= scales.length) {
            return;
        }
        int scale = Integer.parseInt(scales[step].trim());
        client.options.getGuiScale().setValue(scale);
        client.onResolutionChanged();
        LOGGER.info("VVSCALE {} (factor {})", scale, client.getWindow().getScaleFactor());
    }

    /** Dev-only: with -Dvoidvisuals.devOpenMenu=SECTION the menu opens on the title screen once. */
    private static void devOpenMenu(net.minecraft.client.MinecraftClient client) {
        String section = System.getProperty("voidvisuals.devOpenMenu");
        if (section == null || devMenuOpened) {
            return;
        }
        boolean onTitle = client.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen;
        if (onTitle && System.getProperty("voidvisuals.devWorld") != null && !devWorldStarted) {
            // Dev only: create a fresh flat test world so in-world pages can be screenshotted.
            devWorldStarted = true;
            net.minecraft.resource.DataConfiguration data = net.minecraft.resource.DataConfiguration.SAFE_MODE;
            net.minecraft.world.level.LevelInfo info = new net.minecraft.world.level.LevelInfo("VV Dev " + System.currentTimeMillis(),
                    net.minecraft.world.GameMode.CREATIVE, false, net.minecraft.world.Difficulty.PEACEFUL, true,
                    new net.minecraft.world.rule.GameRules(data.enabledFeatures()), data);
            client.createIntegratedServerLoader().createAndStart(info.getLevelName(), info,
                    net.minecraft.world.gen.GeneratorOptions.createTestWorld(),
                    net.minecraft.world.gen.WorldPresets::createTestOptions, client.currentScreen);
            return;
        }
        boolean title = onTitle && System.getProperty("voidvisuals.devWorld") == null;
        boolean inWorld = client.player != null && client.currentScreen == null && client.player.age > 60;
        if (!title && !inWorld) {
            return;
        }
        devMenuOpened = true;
        String lookup = System.getProperty("voidvisuals.devNameswitch");
        if (lookup != null) {
            dev.voidvisuals.nameswitch.Nameswitch.get().apply(lookup);
        }
        String equip = System.getProperty("voidvisuals.devEquip");
        if (equip != null) {
            // Dev only: wear cosmetics by id for screenshots.
            for (String id : equip.split(",")) {
                dev.voidvisuals.cosmetic.Cosmetic c = dev.voidvisuals.cosmetic.CosmeticRegistry.byId(id.trim());
                if (c != null && !dev.voidvisuals.cosmetic.Wardrobe.get().isEquipped(c)) {
                    dev.voidvisuals.cosmetic.Wardrobe.get().toggle(c);
                }
            }
        }
        String give = System.getProperty("voidvisuals.devGive");
        if (give != null && client.player != null) {
            // Dev only: put items in the hotbar for texture screenshots.
            for (String item : give.split(",")) {
                client.player.networkHandler.sendChatCommand("give @s " + item.trim());
            }
        }
        String cmds = System.getProperty("voidvisuals.devCmd");
        if (cmds != null && client.player != null) {
            // Dev only: run commands (time, weather, effects) for screenshots.
            for (String c : cmds.split(";")) {
                client.player.networkHandler.sendChatCommand(c.trim());
            }
        }
        String mods = System.getProperty("voidvisuals.devModules");
        if (mods != null) {
            // Dev only: turn modules on by name; "Name.Setting=value" sets a setting.
            for (String m : mods.split(",")) {
                String name = m.trim();
                String setting = null;
                String value = null;
                int eq = name.indexOf('=');
                int dot = name.indexOf('.');
                if (eq > 0 && dot > 0 && dot < eq) {
                    setting = name.substring(dot + 1, eq);
                    value = name.substring(eq + 1);
                    name = name.substring(0, dot);
                }
                String settingName = setting;
                String settingValue = value;
                modules.byName(name).ifPresent(mod -> {
                    mod.setEnabled(true);
                    if (settingName != null) {
                        for (dev.voidvisuals.setting.Setting<?> st : mod.settings()) {
                            if (st.name().equalsIgnoreCase(settingName)
                                    && st instanceof dev.voidvisuals.setting.ActionSetting action) {
                                // "Module.Preset=Option name" picks that option and runs the action.
                                int at = action.options().indexOf(settingValue);
                                action.set(Math.max(at, 0));
                                action.run();
                            } else if (st.name().equalsIgnoreCase(settingName)) {
                                com.google.gson.JsonElement json = settingValue.matches("-?[0-9.]+")
                                        ? new com.google.gson.JsonPrimitive(Double.parseDouble(settingValue))
                                        : settingValue.equals("true") || settingValue.equals("false")
                                        ? new com.google.gson.JsonPrimitive(Boolean.parseBoolean(settingValue))
                                        : new com.google.gson.JsonPrimitive(settingValue);
                                st.fromJson(json);
                            }
                        }
                    }
                });
            }
        }
        if (System.getProperty("voidvisuals.devStaffTest") != null) {
            dev.voidvisuals.module.Modules.STAFF_ALERT.testAlert();
        }
        if (section.equals("FIRST")) {
            // Dev only: first-person view (for the character arm).
            client.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
            LOGGER.info("Opened menu for dev screenshot: {}", section);
            return;
        }
        if (section.startsWith("WORLD")) {
            // Dev only: show the player from the front (WORLD) or back (WORLD_BACK) without the menu.
            client.options.setPerspective(section.startsWith("WORLD_BACK")
                    ? net.minecraft.client.option.Perspective.THIRD_PERSON_BACK
                    : net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT);
            client.options.hudHidden = !section.endsWith("_HUD");
            LOGGER.info("Opened menu for dev screenshot: {}", section);
            return;
        }
        String sub = null;
        int colon = section.indexOf(':');
        if (colon > 0) {
            sub = section.substring(colon + 1);
            section = section.substring(0, colon);
        }
        if (section.equals("PANELS")) {
            client.setScreen(new dev.voidvisuals.ui.PanelScreen());
            LOGGER.info("Opened menu for dev screenshot: {}", section);
            return;
        }
        config.ui().lastSection = section;
        dev.voidvisuals.ui.VVScreen screen = new dev.voidvisuals.ui.VVScreen();
        client.setScreen(screen);
        if (sub != null && section.equals("SETTINGS")) {
            screen.navigate(new dev.voidvisuals.ui.page.SettingsPage(screen).focus(sub));
            sub = null;
        }
        if (sub != null && modules.byName(sub).isPresent()) {
            // Dev only: -PdevMenu=UTILITY:Freecam opens that module's settings page.
            screen.navigate(new dev.voidvisuals.ui.page.ModuleSettingsPage(screen, modules.byName(sub).get()));
            sub = null;
        }
        if (sub != null && section.equals("COSMETICS")) {
            // Dev only: -PdevMenu=COSMETICS:WEAPONS opens the wardrobe on that slot.
            for (dev.voidvisuals.cosmetic.Slot s : dev.voidvisuals.cosmetic.Slot.values()) {
                if (s.name().equals(sub)) {
                    dev.voidvisuals.ui.page.CosmeticsPage.showSlot(s);
                    screen.navigate(new dev.voidvisuals.ui.page.CosmeticsPage(screen));
                }
            }
            sub = null;
        }
        if (sub != null) {
            dev.voidvisuals.character.CharacterModel c = dev.voidvisuals.character.Characters.get().byId(sub);
            if (c != null) {
                screen.navigate(new dev.voidvisuals.ui.page.CharacterSettingsPage(screen, c));
            }
        }
        LOGGER.info("Opened menu for dev screenshot: {}", section);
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
