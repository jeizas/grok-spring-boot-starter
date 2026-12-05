package io.github.jeizas.grok.exception;

import java.time.Duration;

/**
 * The xAI API returned a non-success HTTP status.
 * The API key is never included in the message or in {@link #toString()}.
 */
public class GrokApiException extends GrokException {

    private final int statusCode;
    private final String responseBody;
    private final String errorCode;
    private final String errorType;
    private final Duration retryAfter;

    public GrokApiException(int statusCode, String message, String responseBody,
                            String errorCode, String errorType, Duration retryAfter) {
        super(message);
        this.statusCode = statusCode;
        this.responseBody = responseBody;
        this.errorCode = errorCode;
        this.errorType = errorType;
        this.retryAfter = retryAfter;
    }

    public int getStatusCode() {
        return statusCode;
    }

    /**
     * Raw response body, when the server sent one. May be large; it is not part of {@link #getMessage()}.
     */
    public String getResponseBody() {
        return responseBody;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public String getErrorType() {
        return errorType;
    }

    /**
     * Parsed {@code Retry-After} value, or {@code null} when the header was absent.
     */
    public Duration getRetryAfter() {
        return retryAfter;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName()
                + "{status=" + statusCode
                + ", errorCode=" + errorCode
                + ", errorType=" + errorType
                + ", message=" + getMessage()
                + "}";
    }
}
