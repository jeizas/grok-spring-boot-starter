package io.github.jeizas.grok;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.Predicate;

import org.reactivestreams.Publisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

/**
 * Retries a call only when it failed before producing a result.
 * A stream that already emitted a chunk is not retried, so callers never see duplicated tokens.
 */
final class StreamRetry {

    private static final Logger log = LoggerFactory.getLogger(StreamRetry.class);

    private StreamRetry() {
    }

    static <T> Mono<T> mono(Mono<T> source, int maxRetries,
                            BiFunction<Long, Throwable, Duration> delay,
                            Predicate<Throwable> retryable) {
        if (maxRetries <= 0) {
            return source;
        }
        return Mono.defer(() -> {
            AtomicLong attempts = new AtomicLong();
            return source.retryWhen(Retry.from(signals -> signals.concatMap(signal ->
                    decide(maxRetries, attempts, false, signal.failure(), delay, retryable))));
        });
    }

    static <T> Flux<T> flux(Flux<T> source, int maxRetries,
                            BiFunction<Long, Throwable, Duration> delay,
                            Predicate<Throwable> retryable) {
        if (maxRetries <= 0) {
            return source;
        }
        return Flux.defer(() -> {
            AtomicBoolean emitted = new AtomicBoolean(false);
            AtomicLong attempts = new AtomicLong();
            return source.doOnNext(item -> emitted.set(true))
                    .retryWhen(Retry.from(signals -> signals.concatMap(signal ->
                            decide(maxRetries, attempts, emitted.get(), signal.failure(), delay, retryable))));
        });
    }

    private static Publisher<?> decide(int maxRetries, AtomicLong attempts, boolean emitted, Throwable failure,
                                       BiFunction<Long, Throwable, Duration> delay, Predicate<Throwable> retryable) {
        long attempt = attempts.getAndIncrement();
        if (emitted || attempt >= maxRetries || !retryable.test(failure)) {
            return Mono.error(failure);
        }
        Duration wait = delay.apply(attempt, failure);
        log.warn("Retrying xAI request (attempt {} of {}) after {}: {}",
                attempt + 1, maxRetries, wait, failure.getMessage());
        if (wait.isZero() || wait.isNegative()) {
            return Mono.just(Boolean.TRUE);
        }
        // Mono.delay emits a value, which is what retryWhen needs in order to resubscribe.
        // Completing empty (Mono.empty or delay().then()) would stall the retry instead.
        return Mono.delay(wait);
    }
}
