package io.github.jeizas.grok.exception;

import java.time.Duration;

/**
 * HTTP 429 from the xAI API. {@link #getRetryAfter()} is set when the server sent {@code Retry-After}.
 */
public class GrokRateLimitException extends GrokApiException {

    public GrokRateLimitException(int statusCode, String message, String responseBody,
                                  String errorCode, String errorType, Duration retryAfter) {
        super(statusCode, message, responseBody, errorCode, errorType, retryAfter);
    }
}
