package dev.voidvisuals.event;

import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Minimal synchronous event bus. Listeners are stored in copy-on-write arrays keyed by the
 * exact event class, so posting is a map lookup plus an array loop with no allocation.
 * Events that fire every frame are mutable singletons reused by their poster.
 */
public final class EventBus {
    @FunctionalInterface
    public interface Listener<E> {
        void on(E event);
    }

    private static final Listener<?>[] NONE = new Listener<?>[0];
    private final Map<Class<?>, Listener<?>[]> listeners = new IdentityHashMap<>();

    public synchronized <E> void subscribe(Class<E> type, Listener<E> listener) {
        Listener<?>[] current = listeners.getOrDefault(type, NONE);
        Listener<?>[] next = Arrays.copyOf(current, current.length + 1);
        next[current.length] = listener;
        listeners.put(type, next);
    }

    @SuppressWarnings("unchecked")
    public <E> void post(E event) {
        Listener<?>[] array = listeners.get(event.getClass());
        if (array == null) {
            return;
        }
        for (Listener<?> listener : array) {
            ((Listener<E>) listener).on(event);
        }
    }

    public boolean hasListeners(Class<?> type) {
        Listener<?>[] array = listeners.get(type);
        return array != null && array.length > 0;
    }
}
