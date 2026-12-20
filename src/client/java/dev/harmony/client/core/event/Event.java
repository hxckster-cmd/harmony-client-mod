package dev.harmony.client.core.event;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Client-thread only. Listeners run in registration order. New subscriptions take
 * effect on the next publication, and closed subscriptions are skipped immediately.
 * Listener failures propagate to the publisher.
 */
public final class Event<T> {
    private List<Listener> listeners = List.of();

    public Subscription subscribe(Consumer<? super T> callback) {
        Objects.requireNonNull(callback, "callback");
        for (Listener listener : listeners) {
            if (listener.callback == callback) {
                throw new IllegalArgumentException("This listener is already subscribed");
            }
        }
        Listener listener = new Listener(callback);
        List<Listener> updated = new ArrayList<>(listeners);
        updated.add(listener);
        listeners = List.copyOf(updated);
        return listener;
    }

    public void publish(T value) {
        List<Listener> snapshot = listeners;
        for (int index = 0; index < snapshot.size(); index++) {
            Listener listener = snapshot.get(index);
            if (listener.active) {
                listener.callback.accept(value);
            }
        }
    }

    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }

    private final class Listener implements Subscription {
        private final Consumer<? super T> callback;
        private boolean active = true;

        private Listener(Consumer<? super T> callback) {
            this.callback = callback;
        }

        @Override
        public void close() {
            if (!active) {
                return;
            }
            active = false;
            List<Listener> updated = new ArrayList<>(listeners);
            updated.remove(this);
            listeners = List.copyOf(updated);
        }
    }
}
