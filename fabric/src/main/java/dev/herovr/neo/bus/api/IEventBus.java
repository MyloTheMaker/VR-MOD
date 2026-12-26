package dev.herovr.neo.bus.api;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** NeoForge's event bus, as far as this mod uses it. dev.herovr.fabric posts the events. */
public final class IEventBus {
    private final Map<Class<?>, List<Consumer<Object>>> all = new ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    public <T extends Event> void addListener(Class<T> type, Consumer<T> listener) {
        all.computeIfAbsent(type, t -> new CopyOnWriteArrayList<>()).add((Consumer<Object>) (Consumer<?>) listener);
    }

    /** Every static method there with {@link SubscribeEvent}. */
    @SuppressWarnings("unchecked")
    public void register(Class<?> holder) {
        for (Method m : holder.getDeclaredMethods()) {
            if (!m.isAnnotationPresent(SubscribeEvent.class)) continue;
            MethodHandle h;
            try { h = MethodHandles.publicLookup().unreflect(m); } catch (IllegalAccessException e) { throw new IllegalStateException(e); }
            addListener((Class<Event>) m.getParameterTypes()[0], e -> {
                try { h.invoke(e); } catch (RuntimeException | Error x) { throw x; } catch (Throwable x) { throw new RuntimeException(x); }
            });
        }
    }

    public <T extends Event> T post(T event) {
        var l = all.get(event.getClass());
        if (l != null) for (Consumer<Object> c : l) {
            c.accept(event);
            if (event.isCanceled()) break;
        }
        return event;
    }
}
