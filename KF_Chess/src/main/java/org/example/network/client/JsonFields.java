package org.example.network.client;

import java.util.List;
import java.util.Map;

final class JsonFields {

    private JsonFields() {}

    static int intValue(Object value) {
        return ((Number) value).intValue();
    }

    static char charValue(Object value) {
        return ((String) value).charAt(0);
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object value) {
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    static List<Object> asList(Object value) {
        return (List<Object>) value;
    }
}
