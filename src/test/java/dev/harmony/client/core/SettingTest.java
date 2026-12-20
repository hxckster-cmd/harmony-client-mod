package dev.harmony.client.core;

import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;
import dev.harmony.client.core.setting.Setting;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SettingTest {
    private enum Mode { FIRST, SECOND }

    @Test
    void roundTripsAllSettingTypes() {
        roundTrip(Setting.bool("toggle", false), true);
        roundTrip(Setting.integer("count", 1, 0, 8), 5);
        roundTrip(Setting.decimal("scale", 1.0, 0.5, 2.0), 1.25);
        roundTrip(Setting.enumeration("mode", Mode.FIRST), Mode.SECOND);
        roundTrip(Setting.color("color", new Setting.Color(0)), new Setting.Color(0xFE8B5CF6));
        roundTrip(Setting.keybind("key", new Setting.Keybind("key.keyboard.h"),
                key -> key.name().startsWith("key.keyboard.")), new Setting.Keybind("key.keyboard.j"));
        roundTrip(Setting.string("label", "Harmony", 100), "Harmony Demo");
    }

    @Test
    void rejectsInvalidDefaultsAndValuesWithoutLosingThePreviousValue() {
        assertThrows(IllegalArgumentException.class, () -> Setting.integer("count", 9, 0, 8));
        Setting<Integer> count = Setting.integer("count", 1, 0, 8);
        assertThrows(IllegalArgumentException.class, () -> count.read(new JsonPrimitive("2")));
        assertThrows(IllegalArgumentException.class, () -> count.read(new JsonPrimitive(1.5)));
        assertThrows(IllegalArgumentException.class, () -> count.read(new JsonPrimitive(4294967298L)));
        assertThrows(IllegalArgumentException.class, () -> count.read(JsonNull.INSTANCE));
        assertThrows(IllegalArgumentException.class, () -> count.set(9));
        assertEquals(1, count.get());
        Setting<Double> decimal = Setting.decimal("decimal", 1.0, 0.0, 2.0);
        assertThrows(IllegalArgumentException.class, () -> decimal.set(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> decimal.set(Double.POSITIVE_INFINITY));
        Setting<String> label = Setting.string("label", "hi", 3);
        assertThrows(IllegalArgumentException.class, () -> label.set("Harmony"));
        Setting<Boolean> enabled = Setting.bool("enabled", false);
        assertThrows(IllegalArgumentException.class, () -> enabled.read(new JsonPrimitive("true")));
    }

    @Test
    void visibilityAndNotificationsFollowActualChanges() {
        Setting<Boolean> toggle = Setting.bool("show", false);
        Setting<String> text = Setting.string("text", "Hi", 8).visibleWhen(toggle::get);
        List<Boolean> updates = new ArrayList<>();
        toggle.onChange(updates::add);
        assertFalse(text.isVisible());
        toggle.set(false);
        toggle.set(true);
        assertTrue(text.isVisible());
        toggle.reset();
        assertFalse(text.isVisible());
        assertEquals(List.of(true, false), updates);
    }

    private static <T> void roundTrip(Setting<T> setting, T value) {
        setting.set(value);
        JsonPrimitive stored = setting.toJson();
        setting.reset();
        assertEquals(setting.defaultValue(), setting.get());
        setting.read(stored);
        assertEquals(value, setting.get());
    }
}
