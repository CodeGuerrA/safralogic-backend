package com.safralogic.backend.modules.storage.domain.util;

public final class ObjectKeyUtils {

    private ObjectKeyUtils() {}

    public static String extractObjectKey(String value) {
        if (value == null || value.isBlank()) return value;
        if (value.contains("://")) {
            int lastSlash = value.lastIndexOf('/');
            if (lastSlash >= 0 && lastSlash < value.length() - 1) {
                return value.substring(lastSlash + 1);
            }
        }
        return value;
    }
}
