package az.ingress.aichatbot.util;

import io.qdrant.client.grpc.JsonWithInt;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Qdrant nöqtə payload-unu Spring AI ilə eyni məntiqlə Java obyektlərinə çevirir.
 */
public final class QdrantPayloadValueConverter {

    private QdrantPayloadValueConverter() {
    }

    public static Map<String, Object> toObjectMap(Map<String, JsonWithInt.Value> payload) {
        if (payload == null || payload.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonWithInt.Value> e : payload.entrySet()) {
            Object v = valueToObject(e.getValue());
            if (v != null) {
                out.put(e.getKey(), v);
            }
        }
        return out;
    }

    private static Object valueToObject(JsonWithInt.Value value) {
        if (value == null) {
            return null;
        }
        return switch (value.getKindCase()) {
            case STRING_VALUE -> value.getStringValue();
            case INTEGER_VALUE -> value.getIntegerValue();
            case DOUBLE_VALUE -> value.getDoubleValue();
            case BOOL_VALUE -> value.getBoolValue();
            case LIST_VALUE -> value.getListValue().getValuesList().stream()
                    .map(QdrantPayloadValueConverter::valueToObject)
                    .collect(Collectors.toList());
            case STRUCT_VALUE -> toObjectMap(value.getStructValue().getFieldsMap());
            case NULL_VALUE, KIND_NOT_SET -> null;
        };
    }
}
