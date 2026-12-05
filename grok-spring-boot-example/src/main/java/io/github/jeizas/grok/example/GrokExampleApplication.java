package io.github.jeizas.grok.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import io.github.jeizas.grok.GrokClient;

@SpringBootApplication
public class GrokExampleApplication {

    public static void main(String[] args) {
        SpringApplication.run(GrokExampleApplication.class, args);
    }

    /**
     * Fails startup with an actionable message when {@code grok.api-key} was not set.
     * Auto-configuration registers the real client when the key is present, and this bean is skipped.
     */
    @Bean
    @ConditionalOnMissingBean(GrokClient.class)
    public GrokClient grokClientRequired() {
        throw new IllegalStateException(
                "Set grok.api-key or the GROK_API_KEY environment variable. Create a key at https://console.x.ai");
    }
}
