package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * One message in a {@code POST /v1/chat/completions} conversation.
 * Roles are the strings the API accepts: {@code system}, {@code user}, {@code assistant}, and {@code tool}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatMessage(
        String role,
        String content,
        String name,
        List<ToolCall> toolCalls,
        String toolCallId,
        String refusal,
        String reasoningContent
) {

    public static ChatMessage system(String content) {
        return text("system", content);
    }

    public static ChatMessage user(String content) {
        return text("user", content);
    }

    public static ChatMessage assistant(String content) {
        return text("assistant", content);
    }

    /**
     * Tool result sent back to the model. {@code content} is the tool's output, usually JSON text.
     */
    public static ChatMessage tool(String toolCallId, String content) {
        if (toolCallId == null || toolCallId.isBlank()) {
            throw new IllegalArgumentException("toolCallId must not be blank");
        }
        return new ChatMessage("tool", content, null, null, toolCallId, null, null);
    }

    public static ChatMessage assistantToolCalls(List<ToolCall> toolCalls) {
        if (toolCalls == null || toolCalls.isEmpty()) {
            throw new IllegalArgumentException("toolCalls must not be empty");
        }
        return new ChatMessage("assistant", null, null, List.copyOf(toolCalls), null, null, null);
    }

    private static ChatMessage text(String role, String content) {
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
        return new ChatMessage(role, content, null, null, null, null, null);
    }
}
