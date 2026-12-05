package io.github.jeizas.grok.exception;

/**
 * The call failed before an HTTP status was received (DNS, connection refused, or a dropped connection).
 * These failures are retried when {@code grok.max-retries} is greater than zero.
 */
public class GrokTransportException extends GrokException {

    public GrokTransportException(String message, Throwable cause) {
        super(message, cause);
    }
}
