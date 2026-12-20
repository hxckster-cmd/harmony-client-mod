package dev.harmony.client.core.module;

import dev.harmony.client.core.event.Event;
import dev.harmony.client.core.setting.Setting;
import dev.harmony.client.util.Identifiers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** All module operations, including lifecycle hooks, run on the client thread. */
public abstract class Module {
    private final String id;
    private final String displayName;
    private final String description;
    private final ModuleCategory category;
    private final Setting<Setting.Keybind> keybind;
    private final Map<String, Setting<?>> settings = new LinkedHashMap<>();
    private final Map<String, Setting<?>> settingsView = Collections.unmodifiableMap(settings);
    private final ArrayList<Event.Subscription> subscriptions = new ArrayList<>();
    private Runnable changed;
    private boolean enabled;
    private boolean transitioning;

    protected Module(String id, String displayName, String description, ModuleCategory category,
                     Setting<Setting.Keybind> keybind) {
        this.id = Identifiers.requirePersistentId(id);
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.description = Objects.requireNonNull(description, "description");
        this.category = Objects.requireNonNull(category, "category");
        this.keybind = Objects.requireNonNull(keybind, "keybind");
    }

    protected final <T> Setting<T> addSetting(Setting<T> setting) {
        if (changed != null) {
            throw new IllegalStateException("Declare module settings before registration");
        }
        if (settings.putIfAbsent(setting.id(), setting) != null) {
            throw new IllegalArgumentException("Duplicate setting ID " + setting.id() + " in " + id);
        }
        return setting;
    }

    public final String id() {
        return id;
    }

    public final String displayName() {
        return displayName;
    }

    public final String description() {
        return description;
    }

    public final ModuleCategory category() {
        return category;
    }

    public final Setting<Setting.Keybind> keybind() {
        return keybind;
    }

    public final Map<String, Setting<?>> settings() {
        return settingsView;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    final void attach(Runnable changed) {
        if (this.changed != null) {
            throw new IllegalStateException("Module already belongs to a manager: " + id);
        }
        this.changed = changed;
        keybind.onChange(value -> changed.run());
        settings.values().forEach(setting -> setting.onChange(value -> changed.run()));
    }

    final void setEnabled(boolean target, boolean persistent) {
        if (transitioning) {
            throw new IllegalStateException("Reentrant lifecycle transition for " + id);
        }
        if (enabled == target) {
            return;
        }

        transitioning = true;
        enabled = target;
        try {
            if (target) {
                try {
                    onEnable();
                } catch (RuntimeException exception) {
                    enabled = false;
                    try {
                        disable();
                    } catch (RuntimeException cleanupFailure) {
                        if (cleanupFailure != exception) {
                            exception.addSuppressed(cleanupFailure);
                        }
                    }
                    throw exception;
                }
            } else {
                disable();
            }
        } finally {
            transitioning = false;
            if (persistent && enabled == target) {
                changed.run();
            }
        }
    }

    /** Called while enabling. The manager closes this subscription on disable or failed enable. */
    protected final <T> void listen(Event<T> event, Consumer<? super T> callback) {
        if (!transitioning || !enabled) {
            throw new IllegalStateException("Subscribe from onEnable");
        }
        subscriptions.add(event.subscribe(callback));
    }

    protected void onEnable() {
    }

    /** Also runs after a failed enable, so implementations should tolerate partial setup. */
    protected void onDisable() {
    }

    private void disable() {
        for (int index = subscriptions.size() - 1; index >= 0; index--) {
            subscriptions.get(index).close();
        }
        subscriptions.clear();
        onDisable();
    }
}
