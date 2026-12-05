package io.github.jeizas.grok;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class StarterMetadataTest {

    @Test
    void starterExposesAutoConfiguration() throws Exception {
        var resource = StarterMetadataTest.class.getClassLoader().getResource(
                "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports");
        assertThat(resource).isNotNull();
        String imports = new String(resource.openStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(imports).contains("io.github.jeizas.grok.autoconfigure.GrokAutoConfiguration");
    }
}
