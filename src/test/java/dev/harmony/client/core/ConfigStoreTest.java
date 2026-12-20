package dev.harmony.client.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.harmony.client.core.config.ConfigStore;
import dev.harmony.client.core.module.ModuleManager;
import dev.harmony.client.core.setting.Setting;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ConfigStoreTest {
    @TempDir
    Path directory;

    @Test
    void flushesLatestModuleStateAndRestoresItOnRestart() throws IOException {
        Path config = directory.resolve("harmony/modules.json");
        ModuleManager manager = new ModuleManager();
        TestModule module = manager.register(new TestModule());
        try (ConfigStore store = new ConfigStore(config, manager)) {
            manager.setEnabled(module, true);
            module.message.set("Changed");
            module.show.set(false);
            module.keybind().set(new Setting.Keybind("key.keyboard.j"));
        }
        manager.shutdown();

        ModuleManager restarted = new ModuleManager();
        TestModule restored = restarted.register(new TestModule());
        try (ConfigStore ignored = new ConfigStore(config, restarted)) {
            assertTrue(restored.isEnabled());
            assertEquals(1, restored.enableCount);
            assertFalse(restored.show.get());
            assertEquals("Changed", restored.message.get());
            assertEquals("key.keyboard.j", restored.keybind().get().name());
            try (var entries = Files.list(config.getParent())) {
                assertEquals(List.of(config), entries.toList());
            }
        } finally {
            restarted.shutdown();
        }
    }

    @Test
    void debouncesWritesUntilClientTickThenWritesWithoutClosing() throws Exception {
        Path config = directory.resolve("modules.json");
        ModuleManager manager = new ModuleManager();
        TestModule module = manager.register(new TestModule());
        try (ConfigStore store = new ConfigStore(config, manager)) {
            module.message.set("First");
            module.message.set("Latest");
            assertFalse(Files.exists(config));
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!Files.exists(config) && System.nanoTime() - deadline < 0) {
                store.tick();
                Thread.sleep(20);
            }
            assertEquals("Latest", read(config).getAsJsonObject("modules").getAsJsonObject(module.id())
                    .getAsJsonObject("settings").get("message").getAsString());
        }
    }

    @Test
    void migratesUnversionedFilesAndKeepsValidSiblingsAndUnknownData() throws IOException {
        Path config = Files.writeString(directory.resolve("modules.json"), """
                {
                  "other": 7,
                  "modules": {
                    "test_module": {
                      "enabled": "true",
                      "keybind": null,
                      "settings": {"show": "false", "message": "Kept", "other": 12}
                    },
                    "unregistered": {"enabled": true}
                  }
                }
                """);
        ModuleManager manager = new ModuleManager();
        TestModule module = manager.register(new TestModule());
        try (ConfigStore ignored = new ConfigStore(config, manager)) {
            assertFalse(module.isEnabled());
            assertTrue(module.show.get());
            assertEquals("Kept", module.message.get());
            assertEquals(module.keybind().defaultValue(), module.keybind().get());
        }
        JsonObject document = read(config);
        assertEquals(1, document.get("version").getAsInt());
        assertEquals(7, document.get("other").getAsInt());
        JsonObject stored = document.getAsJsonObject("modules");
        assertTrue(stored.getAsJsonObject("unregistered").get("enabled").getAsBoolean());
        assertEquals(12, stored.getAsJsonObject(module.id()).getAsJsonObject("settings").get("other").getAsInt());
    }

    @Test
    void leavesUnreadableAndFutureVersionFilesIntact() throws IOException {
        for (String contents : List.of("{broken", "{\"version\":2}", "{\"version\":1.5}", "")) {
            Path config = Files.writeString(directory.resolve("modules.json"), contents);
            ModuleManager manager = new ModuleManager();
            TestModule module = manager.register(new TestModule());
            try (ConfigStore ignored = new ConfigStore(config, manager)) {
                assertFalse(module.isEnabled());
                module.message.set("Changed");
            }
            assertEquals(contents, Files.readString(config));
        }
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
