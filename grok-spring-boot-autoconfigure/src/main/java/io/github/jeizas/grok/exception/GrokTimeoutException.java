package io.github.jeizas.grok.exception;

/**
 * The API accepted the connection but did not produce a response within {@code grok.read-timeout}.
 * Read timeouts are not retried: the request may already have been processed.
 */
public class GrokTimeoutException extends GrokException {

    public GrokTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}
