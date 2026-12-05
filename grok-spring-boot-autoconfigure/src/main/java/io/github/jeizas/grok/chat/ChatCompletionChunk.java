package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * One Server-Sent Event from {@code POST /v1/chat/completions} with {@code stream: true}.
 * The stream ends with a literal {@code data: [DONE]} frame, which the client does not surface.
 * Deltas carry {@code reasoning_content} while a reasoning model thinks and {@code content} as it answers.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatCompletionChunk(
        String id,
        String object,
        Long created,
        String model,
        List<Choice> choices,
        Usage usage,
        String systemFingerprint
) {

    @JsonIgnore
    public Delta firstDelta() {
        if (choices == null || choices.isEmpty()) {
            return null;
        }
        return choices.get(0).delta();
    }

    @JsonIgnore
    public String deltaContent() {
        Delta delta = firstDelta();
        return delta == null ? null : delta.content();
    }

    @JsonIgnore
    public String deltaReasoning() {
        Delta delta = firstDelta();
        return delta == null ? null : delta.reasoningContent();
    }

    @JsonIgnore
    public String finishReason() {
        if (choices == null || choices.isEmpty()) {
            return null;
        }
        return choices.get(0).finishReason();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Choice(Integer index, Delta delta, String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Delta(
            String role,
            String content,
            String reasoningContent,
            List<ToolCall> toolCalls,
            String refusal
    ) {
    }
}
