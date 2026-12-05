package io.github.jeizas.grok;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class RetryDelayTest {

    private final RetryDelay delay = new RetryDelay(
            Duration.ofMillis(200), 2.0d, Duration.ofSeconds(5), Duration.ofSeconds(30));

    @Test
    void firstRetryUsesTheInitialDelay() {
        assertThat(delay.base(0, null)).isEqualTo(Duration.ofMillis(200));
    }

    @Test
    void laterRetriesGrowUntilTheCap() {
        assertThat(delay.base(1, null)).isEqualTo(Duration.ofMillis(400));
        assertThat(delay.base(2, null)).isEqualTo(Duration.ofMillis(800));
        assertThat(delay.base(20, null)).isEqualTo(Duration.ofSeconds(5));
    }

    @Test
    void retryAfterExtendsTheWaitAndIsCapped() {
        assertThat(delay.base(0, Duration.ofSeconds(2))).isEqualTo(Duration.ofSeconds(2));
        assertThat(delay.base(0, Duration.ofMinutes(10))).isEqualTo(Duration.ofSeconds(30));
    }
}
