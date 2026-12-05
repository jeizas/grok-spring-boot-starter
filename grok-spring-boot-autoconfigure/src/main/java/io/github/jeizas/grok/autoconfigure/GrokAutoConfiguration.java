package io.github.jeizas.grok.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.web.reactive.function.client.WebClient;

import io.github.jeizas.grok.GrokClient;

/**
 * Registers {@link GrokClient} when {@code grok.api-key} is set.
 * An application-defined {@code GrokClient} bean replaces this one.
 */
@AutoConfiguration(after = JacksonAutoConfiguration.class)
@ConditionalOnClass(WebClient.class)
@Conditional(OnGrokApiKeyCondition.class)
@EnableConfigurationProperties(GrokProperties.class)
public class GrokAutoConfiguration {

    @Bean(destroyMethod = "")
    @ConditionalOnMissingBean
    public GrokClient grokClient(GrokProperties properties,
                                 ObjectProvider<ObjectMapper> objectMappers,
                                 ObjectProvider<WebClient.Builder> webClientBuilders) {
        ObjectMapper mapper = objectMappers.getIfAvailable(ObjectMapper::new);
        WebClient.Builder builder = webClientBuilders.getIfAvailable(WebClient::builder);
        return new GrokClient(properties, mapper, builder);
    }
}
