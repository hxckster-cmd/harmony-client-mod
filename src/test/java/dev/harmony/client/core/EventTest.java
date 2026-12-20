package dev.harmony.client.core;

import dev.harmony.client.core.event.Event;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class EventTest {
    @Test
    void rejectsDuplicateListenersAndSupportsDeterministicRemoval() {
        Event<Integer> event = new Event<>();
        List<Integer> received = new ArrayList<>();
        Consumer<Integer> first = received::add;
        Event.Subscription subscription = event.subscribe(first);
        assertThrows(IllegalArgumentException.class, () -> event.subscribe(first));
        event.subscribe(number -> received.add(number * 10));

        event.publish(1);
        subscription.close();
        subscription.close();
        event.publish(2);
        assertEquals(List.of(1, 10, 20), received);
    }

    @Test
    void changesDuringPublicationRespectTheCurrentSnapshot() {
        Event<Integer> event = new Event<>();
        List<Integer> received = new ArrayList<>();
        Event.Subscription[] removed = new Event.Subscription[1];
        event.subscribe(number -> {
            if (number == 1) {
                removed[0].close();
                event.subscribe(value -> received.add(value * 10));
            }
        });
        removed[0] = event.subscribe(received::add);

        event.publish(1);
        assertTrue(received.isEmpty());
        event.publish(2);
        assertEquals(List.of(20), received);
    }
}
