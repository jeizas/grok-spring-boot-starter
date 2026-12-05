package io.github.jeizas.grok.responses;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Tool result item sent as Responses API input after a {@code function_call}.
 * Serialized as {@code {"type":"function_call_output","call_id":"...","output":"..."}}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FunctionCallOutput(String type, String callId, String output) {

    public FunctionCallOutput(String callId, String output) {
        this("function_call_output", callId, output);
    }
}
