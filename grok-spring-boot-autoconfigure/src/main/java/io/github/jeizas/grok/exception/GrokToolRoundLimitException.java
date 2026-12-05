package io.github.jeizas.grok.exception;

/**
 * The model was still requesting tool calls when the configured round limit was reached.
 * {@link #getLastResponse()} is the last chat completion or Responses API payload.
 */
public class GrokToolRoundLimitException extends GrokException {

    private final Object lastResponse;

    public GrokToolRoundLimitException(String message, Object lastResponse) {
        super(message);
        this.lastResponse = lastResponse;
    }

    public Object getLastResponse() {
        return lastResponse;
    }

    public <T> T getLastResponse(Class<T> type) {
        return type.cast(lastResponse);
    }
}
