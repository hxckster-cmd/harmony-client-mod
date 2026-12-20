package dev.harmony.client.core.input;

import com.mojang.blaze3d.platform.InputConstants;
import dev.harmony.client.core.module.Module;
import dev.harmony.client.core.module.ModuleManager;
import dev.harmony.client.core.setting.Setting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Bridges Harmony settings with Minecraft's Controls screen on the client thread. */
public final class KeybindManager {
    private final ModuleManager modules;
    private final List<Binding> bindings = new ArrayList<>();

    public KeybindManager(String modId, ModuleManager modules) {
        this.modules = modules;
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(modId, "modules"));
        for (Module module : modules.modules()) {
            InputConstants.Key defaultKey = InputConstants.getKey(module.keybind().defaultValue().name());
            KeyMapping mapping = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key." + modId + "." + module.id(), defaultKey.getType(), defaultKey.getValue(), category));
            bindings.add(new Binding(module, mapping));
        }
    }

    public static Setting<Setting.Keybind> setting(int defaultKeyCode) {
        String defaultName = InputConstants.Type.KEYSYM.getOrCreate(defaultKeyCode).getName();
        return Setting.keybind("keybind", new Setting.Keybind(defaultName), KeybindManager::isValid);
    }

    public void applyConfig() {
        for (Binding binding : bindings) {
            binding.apply(binding.module.keybind().get().name());
        }
        KeyMapping.resetMapping();
    }

    public void tick(Minecraft client) {
        syncBindings();
        boolean canToggle = client.screen == null && client.player != null && client.isWindowActive();
        for (int index = 0; index < bindings.size(); index++) {
            Binding binding = bindings.get(index);
            boolean clicked = false;
            while (binding.mapping.consumeClick()) {
                clicked = true;
            }
            boolean wasDown = binding.wasDown;
            binding.wasDown = binding.mapping.isDown();
            if (clicked && !wasDown && canToggle) {
                modules.setEnabled(binding.module, !binding.module.isEnabled());
            }
        }
    }

    public void syncBindings() {
        boolean updateMappings = false;
        for (int index = 0; index < bindings.size(); index++) {
            Binding binding = bindings.get(index);
            String configured = binding.module.keybind().get().name();
            String actual = KeyBindingHelper.getBoundKeyOf(binding.mapping).getName();
            if (!configured.equals(binding.appliedName)) {
                binding.apply(configured);
                updateMappings = true;
            } else if (!actual.equals(binding.appliedName)) {
                binding.appliedName = actual;
                binding.module.keybind().set(new Setting.Keybind(actual));
            }
        }
        if (updateMappings) {
            KeyMapping.resetMapping();
        }
    }

    private static boolean isValid(Setting.Keybind keybind) {
        if (keybind.name().length() > 64) {
            return false;
        }
        try {
            InputConstants.Key key = InputConstants.getKey(keybind.name());
            if (!key.getName().equals(keybind.name())) {
                return false;
            }
            return switch (key.getType()) {
                case KEYSYM -> key.equals(InputConstants.UNKNOWN)
                        || (key.getValue() >= GLFW.GLFW_KEY_SPACE && key.getValue() <= GLFW.GLFW_KEY_LAST);
                case SCANCODE -> key.getValue() >= 0;
                case MOUSE -> key.getValue() >= GLFW.GLFW_MOUSE_BUTTON_1
                        && key.getValue() <= GLFW.GLFW_MOUSE_BUTTON_LAST;
            };
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static final class Binding {
        private final Module module;
        private final KeyMapping mapping;
        private String appliedName;
        private boolean wasDown;

        private Binding(Module module, KeyMapping mapping) {
            this.module = module;
            this.mapping = mapping;
        }

        private void apply(String name) {
            mapping.setKey(InputConstants.getKey(name));
            appliedName = name;
        }
    }
}
