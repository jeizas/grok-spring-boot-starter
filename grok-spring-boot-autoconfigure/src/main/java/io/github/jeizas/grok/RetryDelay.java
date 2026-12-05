package io.github.jeizas.grok;

import java.time.Duration;

/**
 * Deterministic backoff for retries. Jitter is applied by the caller.
 * {@code retryIndex} 0 is the first retry and waits {@code initial}, unless {@code Retry-After} is longer.
 */
final class RetryDelay {

    private final Duration initial;
    private final double multiplier;
    private final Duration maxBackoff;
    private final Duration retryAfterMax;

    RetryDelay(Duration initial, double multiplier, Duration maxBackoff, Duration retryAfterMax) {
        if (initial == null || initial.isNegative()) {
            throw new IllegalArgumentException("grok.retry-initial-backoff must be >= 0");
        }
        if (multiplier < 1.0d) {
            throw new IllegalArgumentException("grok.retry-multiplier must be >= 1");
        }
        if (maxBackoff == null || maxBackoff.isNegative()) {
            throw new IllegalArgumentException("grok.retry-max-backoff must be >= 0");
        }
        if (retryAfterMax == null || retryAfterMax.isNegative()) {
            throw new IllegalArgumentException("grok.retry-after-max must be >= 0");
        }
        this.initial = initial;
        this.multiplier = multiplier;
        this.maxBackoff = maxBackoff;
        this.retryAfterMax = retryAfterMax;
    }

    Duration retryAfterMax() {
        return retryAfterMax;
    }

    Duration base(long retryIndex, Duration retryAfter) {
        if (retryIndex < 0) {
            throw new IllegalArgumentException("retryIndex must be >= 0");
        }
        double delay = initial.toMillis();
        double cap = maxBackoff.toMillis();
        for (long i = 0; i < retryIndex; i++) {
            delay = Math.min(cap, delay * multiplier);
        }
        delay = Math.min(delay, cap);
        long chosen = (long) delay;
        if (retryAfter != null && !retryAfter.isNegative() && !retryAfter.isZero()) {
            long after = Math.min(retryAfter.toMillis(), retryAfterMax.toMillis());
            chosen = Math.max(chosen, after);
        }
        return Duration.ofMillis(Math.max(chosen, 0));
    }
}
