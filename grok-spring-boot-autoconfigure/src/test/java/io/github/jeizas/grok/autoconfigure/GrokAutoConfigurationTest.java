package io.github.jeizas.grok.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.github.jeizas.grok.GrokClient;

class GrokAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(GrokAutoConfiguration.class));

    @Test
    void createsClientWhenApiKeyIsPresent() {
        runner.withPropertyValues(
                        "grok.api-key=test-key",
                        "grok.base-url=http://127.0.0.1:9",
                        "grok.model=grok-4.6",
                        "grok.connect-timeout=3s",
                        "grok.read-timeout=9s",
                        "grok.max-retries=4",
                        "grok.tool-round-limit=6")
                .run(context -> {
                    assertThat(context).hasSingleBean(GrokClient.class);
                    GrokProperties properties = context.getBean(GrokProperties.class);
                    assertThat(properties.getModel()).isEqualTo("grok-4.6");
                    assertThat(properties.getBaseUrl()).isEqualTo("http://127.0.0.1:9");
                    assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(3));
                    assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(9));
                    assertThat(properties.getMaxRetries()).isEqualTo(4);
                    assertThat(properties.getToolRoundLimit()).isEqualTo(6);
                    assertThat(properties.toString()).doesNotContain("test-key").contains("apiKey='***'");
                });
    }

    @Test
    void skipsClientWhenApiKeyIsMissingOrBlank() {
        runner.run(context -> assertThat(context).doesNotHaveBean(GrokClient.class));
        runner.withPropertyValues("grok.api-key=   ")
                .run(context -> assertThat(context).doesNotHaveBean(GrokClient.class));
    }

    @Test
    void customClientIsLeftInPlace() {
        runner.withUserConfiguration(CustomClient.class)
                .withPropertyValues("grok.api-key=test-key", "grok.base-url=http://127.0.0.1:9")
                .run(context -> {
                    assertThat(context).hasSingleBean(GrokClient.class);
                    assertThat(context.getBean(GrokClient.class)).isSameAs(context.getBean("customGrokClient"));
                });
    }

    @Test
    void configurationMetadataListsTheApiKey() throws Exception {
        try (var input = getClass().getResourceAsStream("/META-INF/spring-configuration-metadata.json")) {
            assertThat(input).isNotNull();
            String json = new String(input.readAllBytes());
            assertThat(json).contains("grok.api-key");
            assertThat(json).contains("grok.base-url");
            assertThat(json).contains("grok.model");
            assertThat(json).contains("grok.read-timeout");
            assertThat(json).contains("grok.max-retries");
        }
    }

    @Configuration
    static class CustomClient {

        @Bean(name = "customGrokClient")
        GrokClient customGrokClient() {
            GrokProperties properties = new GrokProperties();
            properties.setApiKey("custom");
            properties.setBaseUrl("http://127.0.0.1:9");
            return new GrokClient(properties);
        }
    }
}
