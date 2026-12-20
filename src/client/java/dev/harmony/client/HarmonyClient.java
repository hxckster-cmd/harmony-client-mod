package dev.harmony.client;

import dev.harmony.client.core.config.ConfigStore;
import dev.harmony.client.core.event.Event;
import dev.harmony.client.core.input.KeybindManager;
import dev.harmony.client.core.module.ModuleManager;
import dev.harmony.client.module.utility.LifecycleDemoModule;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import static dev.harmony.client.util.HarmonyLog.LOGGER;

public final class HarmonyClient implements ClientModInitializer {
    public static final String MOD_ID = "harmony";

    private ConfigStore config;

    @Override
    public void onInitializeClient() {
        ModuleManager modules = new ModuleManager();
        Event<Minecraft> worldJoin = new Event<>();
        modules.register(new LifecycleDemoModule(worldJoin));
        modules.completeRegistration();

        KeybindManager keybinds = new KeybindManager(MOD_ID, modules);
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> {
            config = new ConfigStore(FabricLoader.getInstance().getConfigDir()
                    .resolve(MOD_ID).resolve("modules.json"), modules);
            keybinds.applyConfig();
            LOGGER.info("Initialized Harmony Client with {} module(s)", modules.modules().size());
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (config != null) {
                keybinds.tick(client);
                config.tick();
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> worldJoin.publish(client));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            try {
                if (config != null) {
                    try {
                        keybinds.syncBindings();
                    } finally {
                        config.close();
                    }
                }
            } finally {
                config = null;
                modules.shutdown();
                LOGGER.info("Stopped Harmony Client");
            }
        });
    }
}
