package dev.harmony.client.core.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import dev.harmony.client.core.event.Event;
import dev.harmony.client.core.module.Module;
import dev.harmony.client.core.module.ModuleManager;
import dev.harmony.client.core.setting.Setting;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import static dev.harmony.client.util.HarmonyLog.LOGGER;

/** The client thread owns the model and creates snapshots. One worker writes snapshots in order. */
public final class ConfigStore implements AutoCloseable {
    private static final int VERSION = 1;
    private static final long DEBOUNCE_NANOS = TimeUnit.MILLISECONDS.toNanos(500);
    private static final Gson GSON = new GsonBuilder().setStrictness(Strictness.STRICT)
            .setPrettyPrinting().create();

    private final Path path;
    private final ModuleManager modules;
    private final Event.Subscription subscription;
    // Keep only the latest queued snapshot if the disk writer falls behind.
    private final ThreadPoolExecutor writer = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1), task -> {
                Thread thread = new Thread(task, "Harmony configuration writer");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.DiscardOldestPolicy());

    private JsonObject template = new JsonObject();
    private boolean readOnly;
    private boolean closed;
    private long revision;
    private long submittedRevision;
    private volatile long savedRevision;
    private long saveAfter;

    public ConfigStore(Path path, ModuleManager modules) {
        this.path = path.toAbsolutePath();
        this.modules = modules;
        load();
        subscription = modules.onChange(module -> markDirty());
    }

    public void tick() {
        if (!readOnly && !closed && revision != submittedRevision && System.nanoTime() - saveAfter >= 0) {
            submit();
        }
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        subscription.close();
        if (!readOnly && savedRevision != revision) {
            submit();
        }
        writer.shutdown();
        try {
            if (!writer.awaitTermination(3, TimeUnit.SECONDS)) {
                LOGGER.warn("Timed out saving Harmony configuration to {}", path);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOGGER.warn("Interrupted while saving Harmony configuration to {}", path);
        }
    }

    private void load() {
        int version;
        try (Reader reader = Files.newBufferedReader(path)) {
            JsonObject loaded = GSON.fromJson(reader, JsonObject.class);
            if (loaded == null) {
                throw new IllegalArgumentException("Expected a JSON object");
            }
            version = versionOf(loaded);
            if (version < 0 || version > VERSION) {
                throw new IllegalArgumentException("Unsupported configuration version " + version);
            }
            template = loaded;
        } catch (NoSuchFileException exception) {
            markDirty();
            return;
        } catch (IOException | JsonParseException | IllegalArgumentException exception) {
            readOnly = true;
            LOGGER.warn("Could not load Harmony configuration at {}. Running with defaults; file left intact.",
                    path, exception);
            return;
        }

        // Version 0 used the same module shape without a schema version.
        JsonObject storedModules = child(template, "modules");
        for (Module module : modules.modules()) {
            JsonObject storedModule = child(storedModules, module.id());
            restore(module, module.keybind(), storedModule.get("keybind"));
            JsonObject settings = child(storedModule, "settings");
            for (Setting<?> setting : module.settings().values()) {
                restore(module, setting, settings.get(setting.id()));
            }
        }
        for (Module module : modules.modules()) {
            JsonElement enabled = child(storedModules, module.id()).get("enabled");
            if (enabled == null) {
                continue;
            }
            if (enabled.isJsonPrimitive() && enabled.getAsJsonPrimitive().isBoolean()) {
                modules.setEnabled(module, enabled.getAsBoolean());
            } else {
                LOGGER.warn("Ignoring invalid enabled state for module {}", module.id());
            }
        }
        if (version < VERSION) {
            markDirty();
        }
    }

    private static int versionOf(JsonObject root) {
        JsonElement raw = root.get("version");
        if (raw == null) {
            return 0;
        }
        if (!raw.isJsonPrimitive() || !raw.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Expected an integer configuration version");
        }
        try {
            return raw.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Expected an integer configuration version", exception);
        }
    }

    private static void restore(Module module, Setting<?> setting, JsonElement raw) {
        if (raw != null) {
            try {
                setting.read(raw);
            } catch (IllegalArgumentException exception) {
                LOGGER.warn("Ignoring invalid setting {}.{}", module.id(), setting.id());
            }
        }
    }

    private void markDirty() {
        revision++;
        saveAfter = System.nanoTime() + DEBOUNCE_NANOS;
    }

    private void submit() {
        JsonObject snapshot = template.deepCopy();
        snapshot.addProperty("version", VERSION);
        JsonObject storedModules = child(snapshot, "modules");
        snapshot.add("modules", storedModules);
        for (Module module : modules.modules()) {
            JsonObject storedModule = child(storedModules, module.id());
            storedModules.add(module.id(), storedModule);
            storedModule.addProperty("enabled", module.isEnabled());
            storedModule.add("keybind", module.keybind().toJson());
            JsonObject settings = child(storedModule, "settings");
            storedModule.add("settings", settings);
            for (Setting<?> setting : module.settings().values()) {
                settings.add(setting.id(), setting.toJson());
            }
        }

        long snapshotRevision = revision;
        submittedRevision = snapshotRevision;
        writer.execute(() -> {
            if (savedRevision >= snapshotRevision) {
                return;
            }
            try {
                write(snapshot);
                savedRevision = snapshotRevision;
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Could not save Harmony configuration to {}", path, exception);
            }
        });
    }

    private void write(JsonObject snapshot) throws IOException {
        Path directory = path.getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "harmony-", ".tmp");
        try {
            try (Writer output = Files.newBufferedWriter(temporary)) {
                GSON.toJson(snapshot, output);
                output.write(System.lineSeparator());
            }
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static JsonObject child(JsonObject object, String key) {
        JsonElement value = object.get(key);
        if (value != null && value.isJsonObject()) {
            return value.getAsJsonObject();
        }
        return new JsonObject();
    }
}
