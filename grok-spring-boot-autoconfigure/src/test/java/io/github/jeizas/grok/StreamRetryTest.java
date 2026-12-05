package io.github.jeizas.grok;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import io.github.jeizas.grok.exception.GrokApiException;
import io.github.jeizas.grok.exception.GrokTransportException;
import reactor.test.StepVerifier;

class StreamRetryTest {

    @Test
    void retriesUntilAValueArrives() {
        AtomicInteger subscriptions = new AtomicInteger();
        var source = reactor.core.publisher.Mono.defer(() -> {
            if (subscriptions.incrementAndGet() < 3) {
                return reactor.core.publisher.Mono.error(new GrokTransportException("down", new java.io.IOException("refused")));
            }
            return reactor.core.publisher.Mono.just("ok");
        });
        StepVerifier.create(StreamRetry.mono(source, 2, (attempt, error) -> Duration.ZERO, error -> true))
                .expectNext("ok")
                .verifyComplete();
        assertThat(subscriptions).hasValue(3);
    }

    @Test
    void doesNotRetryAfterAStreamItemWasEmitted() {
        AtomicInteger subscriptions = new AtomicInteger();
        var source = reactor.core.publisher.Flux.defer(() -> {
            subscriptions.incrementAndGet();
            return reactor.core.publisher.Flux.just("token")
                    .concatWith(reactor.core.publisher.Flux.error(new GrokTransportException("dropped", null)));
        });
        StepVerifier.create(StreamRetry.flux(source, 4, (attempt, error) -> Duration.ZERO, error -> true))
                .expectNext("token")
                .expectError(GrokTransportException.class)
                .verify();
        assertThat(subscriptions).hasValue(1);
    }

    @Test
    void stopsWhenTheErrorIsNotRetryable() {
        AtomicInteger subscriptions = new AtomicInteger();
        var source = reactor.core.publisher.Mono.defer(() -> {
            subscriptions.incrementAndGet();
            return reactor.core.publisher.Mono.<String>error(new GrokApiException(400, "bad", null, null, null, null));
        });
        StepVerifier.create(StreamRetry.mono(source, 3, (attempt, error) -> Duration.ZERO,
                        error -> error instanceof GrokApiException api && api.getStatusCode() >= 500))
                .expectError(GrokApiException.class)
                .verify();
        assertThat(subscriptions).hasValue(1);
    }
}
