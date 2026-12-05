package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Chat Completions {@code response_format}.
 * {@code json_schema} asks the model for an object matching the schema.
 * {@code json_object} asks for any JSON object. {@code text} is free-form text.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseFormat(String type, JsonSchema jsonSchema) {

    public static ResponseFormat text() {
        return new ResponseFormat("text", null);
    }

    public static ResponseFormat jsonObject() {
        return new ResponseFormat("json_object", null);
    }

    public static ResponseFormat jsonSchema(String name, Map<String, Object> schema) {
        return jsonSchema(name, schema, true);
    }

    public static ResponseFormat jsonSchema(String name, Map<String, Object> schema, boolean strict) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("schema name must not be blank");
        }
        if (schema == null) {
            throw new IllegalArgumentException("schema must not be null");
        }
        return new ResponseFormat("json_schema", new JsonSchema(name, null, schema, strict));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record JsonSchema(String name, String description, Map<String, Object> schema, Boolean strict) {
    }
}
