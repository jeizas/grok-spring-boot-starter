package io.github.jeizas.grok.autoconfigure;

import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.util.StringUtils;

/**
 * Matches only when {@code grok.api-key} is present and not blank.
 * Relaxed binding means the environment variable {@code GROK_API_KEY} satisfies the property.
 */
class OnGrokApiKeyCondition extends SpringBootCondition {

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String apiKey = context.getEnvironment().getProperty("grok.api-key");
        if (StringUtils.hasText(apiKey)) {
            return ConditionOutcome.match("grok.api-key is set");
        }
        return ConditionOutcome.noMatch("grok.api-key is missing or blank; GrokClient was not created");
    }
}
