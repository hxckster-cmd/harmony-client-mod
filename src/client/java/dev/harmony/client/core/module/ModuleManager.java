package dev.harmony.client.core.module;

import dev.harmony.client.core.event.Event;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import static dev.harmony.client.util.HarmonyLog.LOGGER;

/** Module registry and lifecycle owner. Access is confined to the client thread. */
public final class ModuleManager {
    private final Map<String, Module> modules = new LinkedHashMap<>();
    private final Collection<Module> modulesView = Collections.unmodifiableCollection(modules.values());
    private final Event<Module> changes = new Event<>();
    private boolean registrationComplete;
    private boolean stopped;

    public <T extends Module> T register(T module) {
        if (registrationComplete || stopped) {
            throw new IllegalStateException("Register modules during client initialization");
        }
        if (modules.containsKey(module.id())) {
            throw new IllegalArgumentException("Duplicate module ID: " + module.id());
        }
        module.attach(() -> changes.publish(module));
        modules.put(module.id(), module);
        return module;
    }

    public void completeRegistration() {
        registrationComplete = true;
    }

    public Collection<Module> modules() {
        return modulesView;
    }

    public Module find(String id) {
        return modules.get(id);
    }

    public Event.Subscription onChange(Consumer<? super Module> callback) {
        return changes.subscribe(callback);
    }

    public void setEnabled(Module module, boolean enabled) {
        if (stopped || modules.get(module.id()) != module) {
            throw new IllegalStateException("Module is outside the active registry: " + module.id());
        }
        transition(module, enabled, true);
    }

    public void shutdown() {
        if (stopped) {
            return;
        }
        stopped = true;
        Module[] order = modules.values().toArray(Module[]::new);
        for (int index = order.length - 1; index >= 0; index--) {
            transition(order[index], false, false);
        }
    }

    private static void transition(Module module, boolean enabled, boolean persistent) {
        try {
            module.setEnabled(enabled, persistent);
        } catch (RuntimeException exception) {
            LOGGER.error("Module {} failed to {}", module.id(), enabled ? "enable" : "disable", exception);
        }
    }
}
