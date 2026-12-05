package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Map;

/**
 * Responses API {@code tool_choice}.
 * Forcing a function uses {@code {"type":"function","name":"..."}}.
 */
public final class ResponsesToolChoice {

    private final Object value;

    private ResponsesToolChoice(Object value) {
        this.value = value;
    }

    @JsonValue
    public Object value() {
        return value;
    }

    public static ResponsesToolChoice auto() {
        return new ResponsesToolChoice("auto");
    }

    public static ResponsesToolChoice none() {
        return new ResponsesToolChoice("none");
    }

    public static ResponsesToolChoice required() {
        return new ResponsesToolChoice("required");
    }

    public static ResponsesToolChoice function(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("tool name must not be blank");
        }
        return new ResponsesToolChoice(Map.of("type", "function", "name", name));
    }
}
