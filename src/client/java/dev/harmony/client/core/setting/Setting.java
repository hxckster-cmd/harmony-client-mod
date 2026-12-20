package dev.harmony.client.core.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.harmony.client.core.event.Event;
import dev.harmony.client.util.Identifiers;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** A validated, client-thread-owned value with a typed JSON representation. */
public final class Setting<T> {
    private final String id;
    private final T defaultValue;
    private final Predicate<T> validator;
    private final Function<JsonPrimitive, T> decoder;
    private final Function<T, JsonPrimitive> encoder;
    private final Event<T> changes = new Event<>();
    private BooleanSupplier visibility = () -> true;
    private T value;

    private Setting(String id, T defaultValue, Predicate<T> validator,
                    Function<JsonPrimitive, T> decoder, Function<T, JsonPrimitive> encoder) {
        this.id = Identifiers.requirePersistentId(id);
        this.validator = validator;
        this.decoder = decoder;
        this.encoder = encoder;
        validate(defaultValue);
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public static Setting<Boolean> bool(String id, boolean defaultValue) {
        return new Setting<>(id, defaultValue, value -> true, json -> {
            if (!json.isBoolean()) {
                throw new IllegalArgumentException("Expected a JSON boolean");
            }
            return json.getAsBoolean();
        }, JsonPrimitive::new);
    }

    public static Setting<Integer> integer(String id, int defaultValue, int min, int max) {
        return new Setting<>(id, defaultValue, value -> value >= min && value <= max,
                json -> {
                    try {
                        return number(json).intValueExact();
                    } catch (ArithmeticException exception) {
                        throw new IllegalArgumentException("Expected a 32-bit integer", exception);
                    }
                }, JsonPrimitive::new);
    }

    public static Setting<Double> decimal(String id, double defaultValue, double min, double max) {
        return new Setting<>(id, defaultValue, value -> Double.isFinite(value) && value >= min && value <= max,
                json -> number(json).doubleValue(), JsonPrimitive::new);
    }

    public static <E extends Enum<E>> Setting<E> enumeration(String id, E defaultValue) {
        Class<E> type = defaultValue.getDeclaringClass();
        return new Setting<>(id, defaultValue, value -> true, json -> Enum.valueOf(type, string(json)),
                value -> new JsonPrimitive(value.name()));
    }

    public static Setting<Color> color(String id, Color defaultValue) {
        return new Setting<>(id, defaultValue, value -> true, json -> {
            String hex = string(json);
            if (!hex.matches("#[0-9a-fA-F]{8}")) {
                throw new IllegalArgumentException("Expected #AARRGGBB");
            }
            return new Color(Integer.parseUnsignedInt(hex.substring(1), 16));
        }, value -> new JsonPrimitive(String.format(Locale.ROOT, "#%08X", value.argb())));
    }

    public static Setting<Keybind> keybind(String id, Keybind defaultValue, Predicate<Keybind> validator) {
        return new Setting<>(id, defaultValue, validator, json -> new Keybind(string(json)),
                value -> new JsonPrimitive(value.name()));
    }

    public static Setting<String> string(String id, String defaultValue, int maxLength) {
        return new Setting<>(id, defaultValue, value -> value.length() <= maxLength,
                Setting::string, JsonPrimitive::new);
    }

    public String id() {
        return id;
    }

    public T get() {
        return value;
    }

    public T defaultValue() {
        return defaultValue;
    }

    public void set(T next) {
        validate(next);
        if (!value.equals(next)) {
            value = next;
            changes.publish(next);
        }
    }

    public void reset() {
        set(defaultValue);
    }

    public Setting<T> visibleWhen(BooleanSupplier visibility) {
        this.visibility = Objects.requireNonNull(visibility, "visibility");
        return this;
    }

    public boolean isVisible() {
        return visibility.getAsBoolean();
    }

    public Event.Subscription onChange(Consumer<? super T> callback) {
        return changes.subscribe(callback);
    }

    public JsonPrimitive toJson() {
        return encoder.apply(value);
    }

    public void read(JsonElement json) {
        if (!json.isJsonPrimitive()) {
            throw new IllegalArgumentException("Expected a JSON primitive for " + id);
        }
        set(decoder.apply(json.getAsJsonPrimitive()));
    }

    private void validate(T value) {
        if (value == null || !validator.test(value)) {
            throw new IllegalArgumentException("Invalid value for setting " + id);
        }
    }

    private static String string(JsonPrimitive json) {
        if (!json.isString()) {
            throw new IllegalArgumentException("Expected a JSON string");
        }
        return json.getAsString();
    }

    private static BigDecimal number(JsonPrimitive json) {
        if (!json.isNumber()) {
            throw new IllegalArgumentException("Expected a JSON number");
        }
        return json.getAsBigDecimal();
    }

    public record Color(int argb) {
    }

    public record Keybind(String name) {
        public Keybind {
            Objects.requireNonNull(name, "name");
        }
    }
}
