package dev.voidvisuals.compat;

import dev.voidvisuals.VoidVisuals;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Optional-mod detection. Iris is queried through its public v0 API by reflection, so the mod
 * builds and runs without Iris on the classpath.
 *
 * <p>When an Iris shader pack is active, the pack owns sky, fog and post-processing. Modules that
 * replace those passes check {@link #shaderPackActive()} and step aside instead of fighting it.
 */
public final class Compat {
    public static final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium");
    public static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");

    private static final MethodHandle IRIS_GET_INSTANCE;
    private static final MethodHandle IRIS_SHADERS_IN_USE;

    static {
        MethodHandle getInstance = null;
        MethodHandle inUse = null;
        if (IRIS) {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                getInstance = lookup.findStatic(api, "getInstance", MethodType.methodType(api));
                inUse = lookup.findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                VoidVisuals.LOGGER.warn("Iris is installed but its API could not be found; assuming no shader pack", e);
            }
        }
        IRIS_GET_INSTANCE = getInstance;
        IRIS_SHADERS_IN_USE = inUse;
    }

    private Compat() {
    }

    /** True while an Iris shader pack is rendering the world. */
    public static boolean shaderPackActive() {
        if (IRIS_GET_INSTANCE == null || IRIS_SHADERS_IN_USE == null) {
            return false;
        }
        try {
            Object api = IRIS_GET_INSTANCE.invoke();
            return (boolean) IRIS_SHADERS_IN_USE.invoke(api);
        } catch (Throwable t) {
            return false;
        }
    }
}
