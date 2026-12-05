package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Responses API {@code reasoning.effort}. Supported values depend on the model. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReasoningOptions(String effort) {

    public static ReasoningOptions effort(String effort) {
        if (effort == null || effort.isBlank()) {
            throw new IllegalArgumentException("effort must not be blank");
        }
        return new ReasoningOptions(effort);
    }
}
