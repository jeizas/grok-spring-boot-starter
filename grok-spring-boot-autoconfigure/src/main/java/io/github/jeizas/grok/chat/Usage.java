package io.github.jeizas.grok.chat;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Token accounting returned with a chat completion. Unknown fields from the API are ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Usage(
        Integer promptTokens,
        Integer completionTokens,
        Integer totalTokens,
        Integer numSourcesUsed,
        Long costInUsdTicks,
        PromptDetails promptTokensDetails,
        CompletionDetails completionTokensDetails
) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PromptDetails(
            Integer textTokens,
            Integer audioTokens,
            Integer imageTokens,
            Integer cachedTokens
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CompletionDetails(
            Integer reasoningTokens,
            Integer audioTokens,
            Integer acceptedPredictionTokens,
            Integer rejectedPredictionTokens
    ) {
    }
}
