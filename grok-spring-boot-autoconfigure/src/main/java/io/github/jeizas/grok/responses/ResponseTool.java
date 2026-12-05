package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Function tool for {@code POST /v1/responses}.
 * The shape is flat: {@code {"type":"function","name":"...","parameters":{...}}}.
 * Chat Completions rejects this shape; use {@code Tool} for that endpoint.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseTool(
        String type,
        String name,
        String description,
        Map<String, Object> parameters,
        Boolean strict
) {

    public static ResponseTool function(String name, String description, Map<String, Object> parameters) {
        return function(name, description, parameters, null);
    }

    public static ResponseTool function(String name, String description, Map<String, Object> parameters, Boolean strict) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("tool name must not be blank");
        }
        if (parameters == null) {
            throw new IllegalArgumentException("tool parameters must not be null");
        }
        return new ResponseTool("function", name, description, parameters, strict);
    }
}
