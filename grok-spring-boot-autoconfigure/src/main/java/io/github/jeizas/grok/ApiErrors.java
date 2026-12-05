package io.github.jeizas.grok;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.HttpHeaders;

import io.github.jeizas.grok.exception.GrokApiException;
import io.github.jeizas.grok.exception.GrokAuthenticationException;
import io.github.jeizas.grok.exception.GrokRateLimitException;

/**
 * Turns an xAI error body into a {@link GrokApiException}.
 * Accepts the OpenAI-compatible object {@code {"error":{"message","type","code"}}}
 * and the flatter {@code {"error":"..."}} / {@code {"message":"..."}} shapes.
 */
final class ApiErrors {

    private ApiErrors() {
    }

    static GrokApiException create(int status, HttpHeaders headers, String body, ObjectMapper mapper) {
        Parsed parsed = parse(body, mapper);
        String message = parsed.message == null || parsed.message.isBlank()
                ? "xAI API request failed with HTTP " + status
                : "HTTP " + status + " from xAI: " + parsed.message;
        Duration retryAfter = retryAfter(headers);
        if (status == 401) {
            return new GrokAuthenticationException(status, message, body, parsed.code, parsed.type, retryAfter);
        }
        if (status == 429) {
            return new GrokRateLimitException(status, message, body, parsed.code, parsed.type, retryAfter);
        }
        return new GrokApiException(status, message, body, parsed.code, parsed.type, retryAfter);
    }

    static Parsed parse(String body, ObjectMapper mapper) {
        if (body == null || body.isBlank()) {
            return Parsed.EMPTY;
        }
        try {
            JsonNode node = mapper.readTree(body);
            if (node == null || !node.isObject()) {
                return new Parsed(truncate(body), null, null);
            }
            JsonNode error = node.get("error");
            if (error != null && error.isObject()) {
                return new Parsed(text(error.get("message")), text(error.get("code")), text(error.get("type")));
            }
            if (error != null && error.isTextual()) {
                return new Parsed(error.asText(), text(node.get("code")), text(node.get("type")));
            }
            if (node.hasNonNull("message")) {
                return new Parsed(node.get("message").asText(), text(node.get("code")), text(node.get("type")));
            }
            return new Parsed(truncate(body), text(node.get("code")), text(node.get("type")));
        } catch (Exception ex) {
            return new Parsed(truncate(body), null, null);
        }
    }

    static Duration retryAfter(HttpHeaders headers) {
        if (headers == null) {
            return null;
        }
        String value = headers.getFirst(HttpHeaders.RETRY_AFTER);
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.chars().allMatch(Character::isDigit)) {
            try {
                return Duration.ofSeconds(Long.parseLong(trimmed));
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        try {
            ZonedDateTime when = ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME);
            Duration remaining = Duration.between(ZonedDateTime.now(), when);
            return remaining.isNegative() ? Duration.ZERO : remaining;
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static String text(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        return node.asText();
    }

    private static String truncate(String body) {
        if (body.length() <= 500) {
            return body;
        }
        return body.substring(0, 500) + "...";
    }

    record Parsed(String message, String code, String type) {
        static final Parsed EMPTY = new Parsed(null, null, null);
    }
}
