package com.sunflower.reputationrisk.multiagent;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class MultiAgentSchemaValidator {
    private MultiAgentSchemaValidator() {
    }

    public static List<String> validate(String agentKey, Map<String, Object> output) {
        List<String> errors = new ArrayList<>();
        if (output == null) {
            errors.add("EMPTY_OUTPUT");
            return errors;
        }
        JsonNode schema = MultiAgentPromptCatalog.schema(agentKey);
        JsonNode required = schema.path("required");
        if (required.isArray()) {
            for (JsonNode field : required) {
                String name = field.asText();
                if (!output.containsKey(name)) errors.add("SCHEMA_REQUIRED_MISSING:" + name);
            }
        }
        JsonNode properties = schema.path("properties");
        if (properties.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> fields = properties.fields();
            while (fields.hasNext()) {
                Map.Entry<String, JsonNode> field = fields.next();
                if (!output.containsKey(field.getKey())) continue;
                Object value = output.get(field.getKey());
                JsonNode fieldSchema = field.getValue();
                if (fieldSchema.has("type") && !matchesType(value, fieldSchema.get("type"))) {
                    errors.add("SCHEMA_TYPE_INVALID:" + field.getKey());
                }
                if (fieldSchema.has("enum") && !matchesEnum(value, fieldSchema.get("enum"))) {
                    errors.add("SCHEMA_ENUM_INVALID:" + field.getKey());
                }
            }
        }
        return errors;
    }

    private static boolean matchesType(Object value, JsonNode type) {
        if (type.isArray()) {
            for (JsonNode item : type) if (matchesType(value, item)) return true;
            return false;
        }
        String expected = type.asText();
        return switch (expected) {
            case "null" -> value == null;
            case "string" -> value instanceof String;
            case "number" -> value instanceof Number;
            case "integer" -> value instanceof Byte || value instanceof Short || value instanceof Integer || value instanceof Long;
            case "boolean" -> value instanceof Boolean;
            case "array" -> value instanceof List<?>;
            case "object" -> value instanceof Map<?, ?>;
            default -> true;
        };
    }

    private static boolean matchesEnum(Object value, JsonNode values) {
        for (JsonNode item : values) {
            if (value == null && item.isNull()) return true;
            if (value != null && String.valueOf(value).equals(item.asText())) return true;
        }
        return false;
    }
}
