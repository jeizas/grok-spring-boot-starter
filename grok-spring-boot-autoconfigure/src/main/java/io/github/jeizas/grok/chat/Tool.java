package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Chat Completions tool definition.
 * This endpoint expects the nested shape {@code {"type":"function","function":{...}}}.
 * The Responses API uses a different, flat shape; see {@code ResponseTool}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Tool(String type, FunctionDefinition function) {

    public static Tool function(String name, String description, Map<String, Object> parameters) {
        return function(name, description, parameters, null);
    }

    public static Tool function(String name, String description, Map<String, Object> parameters, Boolean strict) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("tool name must not be blank");
        }
        if (parameters == null) {
            throw new IllegalArgumentException("tool parameters must not be null");
        }
        return new Tool("function", new FunctionDefinition(name, description, parameters, strict));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FunctionDefinition(String name, String description, Map<String, Object> parameters, Boolean strict) {
    }
}
