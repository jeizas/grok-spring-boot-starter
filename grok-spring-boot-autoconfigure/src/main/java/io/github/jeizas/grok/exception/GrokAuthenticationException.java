package io.github.jeizas.grok.exception;

import java.time.Duration;

/**
 * HTTP 401 from the xAI API. The API key is missing, blank, or rejected.
 */
public class GrokAuthenticationException extends GrokApiException {

    public GrokAuthenticationException(int statusCode, String message, String responseBody,
                                       String errorCode, String errorType, Duration retryAfter) {
        super(statusCode, message, responseBody, errorCode, errorType, retryAfter);
    }
}
