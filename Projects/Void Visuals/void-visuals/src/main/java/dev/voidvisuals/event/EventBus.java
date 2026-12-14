package dev.voidvisuals.event;

import dev.voidvisuals.VoidVisuals;
import dev.voidvisuals.module.Module;
import dev.voidvisuals.perf.Perf;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Minimal synchronous event bus. Listeners are stored in copy-on-write arrays keyed by the
 * exact event class, so posting is a map lookup plus an array loop with no allocation.
 * Events that fire every frame are mutable singletons reused by their poster.
 *
 * <p>Each listener remembers which module subscribed it (found once, from the call stack). A
 * disabled module's listeners are skipped entirely, and with the debug overlay on, each
 * listener's time is added to its module's line.
 */
public final class EventBus {
    @FunctionalInterface
    public interface Listener<E> {
        void on(E event);
    }

    private static final class Entry {
        final Listener<Object> listener;
        final Class<?> ownerClass;
        Module owner;
        boolean resolved;
        int perfId = -1;

        Entry(Listener<Object> listener, Class<?> ownerClass) {
            this.listener = listener;
            this.ownerClass = ownerClass;
        }

        /** The subscribing module, looked up once the module list exists. */
        Module owner() {
            if (!resolved && VoidVisuals.modules() != null) {
                resolved = true;
                if (ownerClass != null) {
                    for (Module m : VoidVisuals.modules().all()) {
                        if (m.getClass() == ownerClass) {
                            owner = m;
                        }
                    }
                }
            }
            return owner;
        }

        int perfId() {
            if (perfId < 0) {
                Module m = owner();
                String label = m != null ? m.name() : ownerClass != null ? ownerClass.getSimpleName() : "Other";
                perfId = Perf.id(label);
            }
            return perfId;
        }
    }

    private static final Entry[] NONE = new Entry[0];
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private final Map<Class<?>, Entry[]> listeners = new IdentityHashMap<>();

    @SuppressWarnings("unchecked")
    public synchronized <E> void subscribe(Class<E> type, Listener<E> listener) {
        Class<?> owner = WALKER.walk(frames -> frames.map(StackWalker.StackFrame::getDeclaringClass)
                .filter(c -> c != EventBus.class).findFirst().orElse(null));
        Entry[] current = listeners.getOrDefault(type, NONE);
        Entry[] next = Arrays.copyOf(current, current.length + 1);
        next[current.length] = new Entry((Listener<Object>) listener, owner);
        listeners.put(type, next);
    }

    public <E> void post(E event) {
        Entry[] array = listeners.get(event.getClass());
        if (array == null) {
            return;
        }
        boolean timing = Perf.on;
        for (Entry e : array) {
            Module m = e.owner();
            if (m != null && !m.isEnabled()) {
                continue;
            }
            if (timing) {
                long t = System.nanoTime();
                e.listener.on(event);
                Perf.end(e.perfId(), t);
            } else {
                e.listener.on(event);
            }
        }
    }

    public boolean hasListeners(Class<?> type) {
        Entry[] array = listeners.get(type);
        return array != null && array.length > 0;
    }
}
