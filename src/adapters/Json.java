package adapters;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;

public final class Json {
    private static final ObjectMapper mapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    public static JsonNode read(String text) {
        try {
            JsonNode fields = mapper.readTree(text);
            if (fields == null || !fields.isObject()) {
                throw new IllegalArgumentException("Нужен JSON-объект.");
            }
            return fields;
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Неверный JSON.");
        }
    }

    public static String write(Map<String, ?> fields) {
        try {
            return mapper.writeValueAsString(fields);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Не удалось собрать JSON.", e);
        }
    }
}
