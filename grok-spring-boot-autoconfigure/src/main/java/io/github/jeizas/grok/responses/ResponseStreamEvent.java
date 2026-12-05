package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;

import java.util.List;

import io.github.jeizas.grok.exception.GrokStreamException;

/**
 * One Server-Sent Event from {@code POST /v1/responses} with {@code stream: true}.
 * Events are named ({@code response.output_text.delta}, {@code response.completed}, ...).
 * There is no {@code [DONE]} sentinel; {@code response.completed} ends the stream.
 */
public record ResponseStreamEvent(String eventName, String type, String delta, JsonNode payload) {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public boolean textDelta() {
        return "response.output_text.delta".equals(type);
    }

    public boolean reasoningDelta() {
        return "response.reasoning_summary_text.delta".equals(type);
    }

    public boolean completed() {
        return "response.completed".equals(type);
    }

    /**
     * The full response object carried by {@code response.completed}, or {@code null} on other events.
     */
    @JsonIgnore
    public GrokResponse response() {
        if (payload == null) {
            return null;
        }
        JsonNode node = payload.get("response");
        if (node == null || node.isNull()) {
            return null;
        }
        try {
            return MAPPER.treeToValue(node, GrokResponse.class);
        } catch (JacksonException ex) {
            throw new GrokStreamException("Failed to read the completed response event", ex);
        }
    }
}
