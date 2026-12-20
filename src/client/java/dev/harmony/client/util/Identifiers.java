package dev.harmony.client.util;

import java.util.Objects;
import java.util.regex.Pattern;

public final class Identifiers {
    private static final Pattern PERSISTENT_ID = Pattern.compile("[a-z][a-z0-9_]*");

    private Identifiers() {
    }

    public static String requirePersistentId(String id) {
        if (!PERSISTENT_ID.matcher(Objects.requireNonNull(id, "id")).matches()) {
            throw new IllegalArgumentException("Invalid persistent ID: " + id);
        }
        return id;
    }
}
