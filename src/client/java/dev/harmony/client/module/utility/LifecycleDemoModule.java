package dev.harmony.client.module.utility;

import com.mojang.blaze3d.platform.InputConstants;
import dev.harmony.client.core.event.Event;
import dev.harmony.client.core.input.KeybindManager;
import dev.harmony.client.core.module.Module;
import dev.harmony.client.core.module.ModuleCategory;
import dev.harmony.client.core.setting.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class LifecycleDemoModule extends Module {
    private final Setting<Boolean> showOnJoin = addSetting(Setting.bool("show_on_join", true));
    private final Setting<String> message = addSetting(Setting.string(
            "message", "Harmony Demo enabled", 100));
    private final Event<Minecraft> worldJoin;

    public LifecycleDemoModule(Event<Minecraft> worldJoin) {
        super("lifecycle_demo", "Harmony Demo", "Shows a local action-bar message on enable and world join.",
                ModuleCategory.UTILITY, KeybindManager.setting(InputConstants.KEY_H));
        this.worldJoin = worldJoin;
    }

    @Override
    protected void onEnable() {
        listen(worldJoin, client -> {
            if (showOnJoin.get()) {
                showMessage(client);
            }
        });
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) {
            showMessage(client);
        }
    }

    private void showMessage(Minecraft client) {
        client.gui.setOverlayMessage(Component.literal(message.get()), false);
    }
}
