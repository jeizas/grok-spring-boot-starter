package io.github.jeizas.grok;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import io.github.jeizas.grok.exception.GrokAuthenticationException;
import io.github.jeizas.grok.exception.GrokRateLimitException;

class ApiErrorsTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void parsesOpenAiStyleErrorObject() {
        GrokAuthenticationException ex = (GrokAuthenticationException) ApiErrors.create(
                401,
                new HttpHeaders(),
                "{\"error\":{\"message\":\"Incorrect API key provided\",\"type\":\"invalid_request_error\",\"code\":\"invalid_api_key\"}}",
                mapper);
        assertThat(ex.getMessage()).contains("Incorrect API key provided");
        assertThat(ex.getErrorCode()).isEqualTo("invalid_api_key");
        assertThat(ex.getErrorType()).isEqualTo("invalid_request_error");
        assertThat(ex.getResponseBody()).contains("invalid_api_key");
        assertThat(ex.toString()).contains("401").doesNotContain("sk-live-secret");
    }

    @Test
    void parsesFlatErrorStringAndNumericRetryAfter() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, "3");
        GrokRateLimitException ex = (GrokRateLimitException) ApiErrors.create(
                429, headers, "{\"error\":\"slow down\"}", mapper);
        assertThat(ex.getMessage()).contains("slow down");
        assertThat(ex.getRetryAfter()).isEqualTo(Duration.ofSeconds(3));
    }

    @Test
    void parsesHttpDateRetryAfter() {
        ZonedDateTime when = ZonedDateTime.now(ZoneOffset.UTC).plusSeconds(30);
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, DateTimeFormatter.RFC_1123_DATE_TIME.format(when));
        Duration retryAfter = ApiErrors.retryAfter(headers);
        assertThat(retryAfter).isNotNull();
        assertThat(retryAfter.getSeconds()).isBetween(5L, 40L);
    }
}
