package dev.harmony.client.core;

import dev.harmony.client.core.event.Event;
import dev.harmony.client.core.module.Module;
import dev.harmony.client.core.module.ModuleCategory;
import dev.harmony.client.core.setting.Setting;

final class TestModule extends Module {
    final Setting<Boolean> show = addSetting(Setting.bool("show", true));
    final Setting<String> message = addSetting(Setting.string("message", "Default", 32));
    final Event<Integer> event = new Event<>();
    boolean failEnable;
    int enableCount;
    int disableCount;
    int received;

    TestModule() {
        super("test_module", "Test", "Exercises the module lifecycle", ModuleCategory.UTILITY,
                Setting.keybind("keybind", new Setting.Keybind("key.keyboard.h"),
                        key -> key.name().startsWith("key.keyboard.")));
    }

    @Override
    protected void onEnable() {
        enableCount++;
        listen(event, value -> received += value);
        if (failEnable) {
            throw new IllegalStateException("Test enable failure");
        }
    }

    @Override
    protected void onDisable() {
        disableCount++;
    }
}
