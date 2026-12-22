package dev.voidvisuals.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Owns every module. Modules are registered explicitly in {@link #registerAll()}. */
public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void registerAll() {
        for (Module module : Modules.all()) {
            register(module);
        }
    }

    public void register(Module module) {
        if (byName(module.name()).isPresent()) {
            throw new IllegalStateException("Duplicate module name: " + module.name());
        }
        modules.add(module);
    }

    public List<Module> all() {
        return Collections.unmodifiableList(modules);
    }

    /** The modules the menu lists: all but the parts of other modules. */
    public List<Module> listed() {
        return modules.stream().filter(m -> m.parent() == null).toList();
    }

    public List<Module> inCategory(Category category) {
        return listed().stream().filter(m -> m.category() == category).toList();
    }

    public Optional<Module> byName(String name) {
        return modules.stream().filter(m -> m.name().equalsIgnoreCase(name)).findFirst();
    }

    /** Forwards a key press to every enabled module. */
    public void onKey(int key) {
        for (Module m : modules) {
            if (m.isEnabled()) {
                m.onKeyPressed(key);
            }
        }
    }

    /** Ticks every enabled module. Called from the client tick event. */
    public void tick() {
        boolean timing = dev.voidvisuals.perf.Perf.on;
        for (Module m : modules) {
            if (m.isEnabled()) {
                if (timing) {
                    long t = System.nanoTime();
                    m.onTick();
                    dev.voidvisuals.perf.Perf.end(dev.voidvisuals.perf.Perf.id(m.name()), t);
                } else {
                    m.onTick();
                }
            }
        }
    }
}
