package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Responses API {@code text} object. Structured output is {@code text.format}
 * with {@code type=json_schema}, not Chat Completions' {@code response_format}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseText(Format format) {

    public static ResponseText text() {
        return new ResponseText(new Format("text", null, null, null));
    }

    public static ResponseText jsonObject() {
        return new ResponseText(new Format("json_object", null, null, null));
    }

    public static ResponseText jsonSchema(String name, Map<String, Object> schema) {
        return jsonSchema(name, schema, true);
    }

    public static ResponseText jsonSchema(String name, Map<String, Object> schema, boolean strict) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("schema name must not be blank");
        }
        if (schema == null) {
            throw new IllegalArgumentException("schema must not be null");
        }
        return new ResponseText(new Format("json_schema", name, schema, strict));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Format(String type, String name, Map<String, Object> schema, Boolean strict) {
    }
}
