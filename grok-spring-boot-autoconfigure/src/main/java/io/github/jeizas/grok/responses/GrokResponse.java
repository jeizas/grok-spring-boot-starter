package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

import io.github.jeizas.grok.exception.GrokException;

/**
 * Body of {@code POST /v1/responses}. {@code output} mixes messages, reasoning items, and function calls.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GrokResponse(
        String id,
        String object,
        String status,
        String model,
        Long createdAt,
        List<OutputItem> output,
        ResponseUsage usage,
        String previousResponseId,
        JsonNode error
) {

    /** Concatenated {@code output_text} parts from message items. */
    @JsonIgnore
    public String text() {
        if (output == null || output.isEmpty()) {
            return null;
        }
        StringBuilder text = new StringBuilder();
        for (OutputItem item : output) {
            if (!"message".equals(item.type()) || item.content() == null) {
                continue;
            }
            for (OutputContent part : item.content()) {
                if (part.text() != null && ("output_text".equals(part.type()) || part.type() == null)) {
                    text.append(part.text());
                }
            }
        }
        return text.isEmpty() ? null : text.toString();
    }

    @JsonIgnore
    public String requireText() {
        String text = text();
        if (text == null || text.isEmpty()) {
            throw new GrokException("Response " + id + " did not contain output text (status=" + status + ")");
        }
        return text;
    }

    @JsonIgnore
    public List<OutputItem> functionCalls() {
        if (output == null || output.isEmpty()) {
            return List.of();
        }
        List<OutputItem> calls = new ArrayList<>();
        for (OutputItem item : output) {
            if ("function_call".equals(item.type())) {
                calls.add(item);
            }
        }
        return List.copyOf(calls);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OutputItem(
            String type,
            String id,
            String role,
            String status,
            List<OutputContent> content,
            String name,
            String arguments,
            String callId
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OutputContent(String type, String text, JsonNode annotations) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ResponseUsage(
            Integer inputTokens,
            Integer outputTokens,
            Integer totalTokens,
            JsonNode inputTokensDetails,
            JsonNode outputTokensDetails
    ) {
    }
}
