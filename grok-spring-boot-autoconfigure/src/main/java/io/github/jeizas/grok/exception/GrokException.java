package io.github.jeizas.grok.exception;

/**
 * Base exception for failures thrown by {@code GrokClient}.
 * Programming errors such as a null request use {@link IllegalArgumentException} instead.
 */
public class GrokException extends RuntimeException {

    public GrokException(String message) {
        super(message);
    }

    public GrokException(String message, Throwable cause) {
        super(message, cause);
    }
}
