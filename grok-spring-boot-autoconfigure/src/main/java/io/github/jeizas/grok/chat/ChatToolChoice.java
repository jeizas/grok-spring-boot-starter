package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Map;

/**
 * Chat Completions {@code tool_choice}.
 * Forcing a function uses {@code {"type":"function","function":{"name":"..."}}}.
 * The Responses API rejects that object; use {@code ResponsesToolChoice} there.
 */
public final class ChatToolChoice {

    private final Object value;

    private ChatToolChoice(Object value) {
        this.value = value;
    }

    @JsonValue
    public Object value() {
        return value;
    }

    public static ChatToolChoice auto() {
        return new ChatToolChoice("auto");
    }

    public static ChatToolChoice none() {
        return new ChatToolChoice("none");
    }

    public static ChatToolChoice required() {
        return new ChatToolChoice("required");
    }

    public static ChatToolChoice function(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("tool name must not be blank");
        }
        return new ChatToolChoice(Map.of(
                "type", "function",
                "function", Map.of("name", name)));
    }
}
