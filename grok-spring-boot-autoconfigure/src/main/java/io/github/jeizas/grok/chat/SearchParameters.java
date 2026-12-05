package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/**
 * Optional live-search settings on a chat completion.
 * {@code mode} is {@code off}, {@code auto}, or {@code on} (the API default when the object is omitted).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SearchParameters(
        String mode,
        Boolean returnCitations,
        Integer maxSearchResults,
        String fromDate,
        String toDate,
        List<Map<String, Object>> sources
) {
}
