package dev.voidvisuals.compat;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.setting.KeybindSetting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.Supplier;

/**
 * Bridge to the Freecam mod (id {@code freecam}, by hashalite and Matt Sturgeon) when the player has
 * it installed. Everything goes through reflection on its public static API, so Void Visuals builds and
 * runs without it and falls back to its own freecam if it is missing or its API changed.
 *
 * <p>Classes are looked up without being initialized: this runs while Void Visuals' modules are built,
 * before the game is up, and some Freecam classes (its camera entity) set themselves up from the
 * running client in their static initializers.
 */
public final class FreecamMod {
    private static final MethodHandle IS_ENABLED;
    private static final MethodHandle TOGGLE;
    private static final MethodHandle GET_CAMERA;
    private static final MethodHandle CONFIG_SCREEN;
    private static final Class<?> CONFIG_CLASS;
    private static final Class<?> BINDINGS_CLASS;
    private static final MethodHandle BINDING_GET;
    /** ModBindings.KEY_TOGGLE, looked up on first use (reading enum constants initializes the enum). */
    private static Object toggleBindingEnum;

    /** True when the Freecam mod is loaded and every method this bridge needs was found. */
    public static final boolean AVAILABLE;

    static {
        MethodHandle isEnabled = null;
        MethodHandle toggle = null;
        MethodHandle camera = null;
        MethodHandle screen = null;
        Class<?> config = null;
        Class<?> bindings = null;
        MethodHandle get = null;
        boolean ok = false;
        if (FabricLoader.getInstance().isModLoaded("freecam")) {
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                Class<?> freecam = load("net.xolt.freecam.Freecam");
                isEnabled = lookup.findStatic(freecam, "isEnabled", MethodType.methodType(boolean.class));
                toggle = lookup.findStatic(freecam, "toggle", MethodType.methodType(void.class));
                Class<?> cameraClass = load("net.xolt.freecam.util.FreeCamera");
                camera = lookup.findStatic(freecam, "getFreeCamera", MethodType.methodType(cameraClass))
                        .asType(MethodType.methodType(Entity.class));
                config = load("net.xolt.freecam.config.ModConfig");
                Class<?> autoConfig = load("me.shedaniel.autoconfig.AutoConfig");
                screen = lookup.findStatic(autoConfig, "getConfigScreen", MethodType.methodType(Supplier.class, Class.class, Screen.class));
                bindings = load("net.xolt.freecam.config.ModBindings");
                Class<?> mapping = load("net.xolt.freecam.config.keys.FreecamKeyMapping");
                get = lookup.findVirtual(bindings, "get", MethodType.methodType(mapping))
                        .asType(MethodType.methodType(KeyBinding.class, Object.class));
                ok = bindings.isEnum();
            } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
                VoidVisuals.LOGGER.warn("Freecam mod is loaded but its API was not found; using Void Visuals' own freecam", e);
            }
        }
        IS_ENABLED = isEnabled;
        TOGGLE = toggle;
        GET_CAMERA = camera;
        CONFIG_SCREEN = screen;
        CONFIG_CLASS = config;
        BINDINGS_CLASS = bindings;
        BINDING_GET = get;
        AVAILABLE = ok;
    }

    private FreecamMod() {
    }

    private static Class<?> load(String name) throws ClassNotFoundException {
        return Class.forName(name, false, FreecamMod.class.getClassLoader());
    }

    /** True while the Freecam mod's camera is on. */
    public static boolean isEnabled() {
        if (!AVAILABLE) {
            return false;
        }
        try {
            return (boolean) IS_ENABLED.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Turns the Freecam mod's camera on or off (it checks for a world and server rules itself). */
    public static void toggle() {
        if (!AVAILABLE) {
            return;
        }
        try {
            TOGGLE.invokeExact();
        } catch (Throwable t) {
            VoidVisuals.LOGGER.warn("Freecam mod toggle failed", t);
        }
    }

    /** The Freecam mod's camera entity while it is on, else null. */
    public static Entity camera() {
        if (!AVAILABLE) {
            return null;
        }
        try {
            return (Entity) GET_CAMERA.invokeExact();
        } catch (Throwable t) {
            return null;
        }
    }

    /** Opens the Freecam mod's own settings screen on top of {@code parent}. */
    public static void openSettings(Screen parent) {
        if (!AVAILABLE) {
            return;
        }
        try {
            Supplier<?> screen = (Supplier<?>) CONFIG_SCREEN.invoke(CONFIG_CLASS, parent);
            MinecraftClient.getInstance().setScreen((Screen) screen.get());
        } catch (Throwable t) {
            VoidVisuals.LOGGER.warn("Could not open the Freecam mod's settings", t);
        }
    }

    /**
     * Binds the Freecam mod's toggle key ({@link KeybindSetting#UNBOUND} unbinds it), so it and Void
     * Visuals' Freecam never both react to the same key. Returns quietly when nothing changes.
     */
    public static void setToggleKey(int glfwKey) {
        if (!AVAILABLE) {
            return;
        }
        try {
            if (toggleBindingEnum == null) {
                for (Object constant : BINDINGS_CLASS.getEnumConstants()) {
                    if (((Enum<?>) constant).name().equals("KEY_TOGGLE")) {
                        toggleBindingEnum = constant;
                    }
                }
                if (toggleBindingEnum == null) {
                    return;
                }
            }
            KeyBinding binding = (KeyBinding) BINDING_GET.invokeExact(toggleBindingEnum);
            InputUtil.Key key = glfwKey == KeybindSetting.UNBOUND ? InputUtil.UNKNOWN_KEY : InputUtil.Type.KEYSYM.createFromCode(glfwKey);
            if (!KeyBindingHelper.getBoundKeyOf(binding).equals(key)) {
                binding.setBoundKey(key);
                KeyBinding.updateKeysByCode();
            }
        } catch (Throwable t) {
            VoidVisuals.LOGGER.warn("Could not set the Freecam mod's toggle key", t);
        }
    }
}
