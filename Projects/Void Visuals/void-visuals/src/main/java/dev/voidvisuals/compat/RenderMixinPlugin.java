package dev.voidvisuals.compat;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Mixin plugin for the render-pipeline hooks (voidvisuals.render.mixins.json). Those classes are
 * also changed by Sodium and Iris, so their injections are optional there (defaultRequire 0): if
 * another mod has rewritten a method, that one effect is skipped instead of crashing the game.
 * This plugin records which hooks applied so the log says what was skipped.
 */
public final class RenderMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOG = LoggerFactory.getLogger("voidvisuals");

    @Override
    public void onLoad(String mixinPackage) {
        boolean sodium = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium");
        boolean iris = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris");
        if (sodium || iris) {
            LOG.info("Void Visuals: {}{}{} found; render hooks are optional and step aside where needed",
                    sodium ? "Sodium" : "", sodium && iris ? " and " : "", iris ? "Iris" : "");
        }
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return true;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        // Count the injected handler methods that actually landed in the target class.
        String prefix = "vv$";
        long landed = targetClass.methods.stream().filter(m -> m.name.contains(prefix)).count();
        if (landed == 0) {
            LOG.warn("Void Visuals: {} did not hook into {}; that effect is off", mixinClassName, targetClassName);
        }
    }
}
