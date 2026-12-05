package io.github.jeizas.grok.exception;

/**
 * A streaming response could not be parsed, or an SSE frame exceeded the configured buffer.
 */
public class GrokStreamException extends GrokException {

    public GrokStreamException(String message) {
        super(message);
    }

    public GrokStreamException(String message, Throwable cause) {
        super(message, cause);
    }
}
