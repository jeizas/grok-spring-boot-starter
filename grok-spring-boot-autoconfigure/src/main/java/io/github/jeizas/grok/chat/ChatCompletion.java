package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Body of a non-streaming {@code POST /v1/chat/completions} response ({@code object = chat.completion}).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatCompletion(
        String id,
        String object,
        Long created,
        String model,
        List<Choice> choices,
        Usage usage,
        JsonNode citations,
        String systemFingerprint,
        String serviceTier
) {

    @JsonIgnore
    public ChatMessage firstMessage() {
        if (choices == null || choices.isEmpty()) {
            return null;
        }
        return choices.get(0).message();
    }

    /** Assistant text from the first choice, or {@code null} when the model returned only tool calls. */
    @JsonIgnore
    public String content() {
        ChatMessage message = firstMessage();
        return message == null ? null : message.content();
    }

    @JsonIgnore
    public List<ToolCall> toolCalls() {
        ChatMessage message = firstMessage();
        if (message == null || message.toolCalls() == null) {
            return List.of();
        }
        return message.toolCalls();
    }

    @JsonIgnore
    public String finishReason() {
        if (choices == null || choices.isEmpty()) {
            return null;
        }
        return choices.get(0).finishReason();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Choice(Integer index, ChatMessage message, String finishReason) {
    }
}
