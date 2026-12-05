package io.github.jeizas.grok.autoconfigure;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import io.github.jeizas.grok.GrokModels;

/**
 * Configuration for {@code GrokClient}. The client is created only when {@code grok.api-key} is set
 * to a non-blank value. Prefer an environment variable ({@code GROK_API_KEY} or {@code XAI_API_KEY}
 * mapped onto this property) and do not commit the key.
 */
@ConfigurationProperties(prefix = "grok")
public class GrokProperties {

    /**
     * xAI API key sent as {@code Authorization: Bearer}. A blank value leaves the client unregistered.
     */
    private String apiKey;

    /**
     * API root, including the {@code /v1} prefix. The documented default is {@code https://api.x.ai/v1}.
     */
    private String baseUrl = GrokModels.DEFAULT_BASE_URL;

    /**
     * Model used when a request does not set one. {@code grok-4.7} is the current general-purpose model.
     */
    private String model = GrokModels.DEFAULT;

    /**
     * TCP connect timeout.
     */
    private Duration connectTimeout = Duration.ofSeconds(10);

    /**
     * Maximum idle time between bytes from the API. Raise this for reasoning models; the xAI docs
     * use a timeout of up to 3600s so a long thinking phase is not cut off.
     */
    private Duration readTimeout = Duration.ofSeconds(120);

    /**
     * Extra attempts after a failed call. Retries cover HTTP 408, 409, 425, 429, and 5xx, plus
     * connection failures that happen before a response. Read timeouts are not retried. Zero disables retries.
     */
    private int maxRetries = 2;

    /**
     * Delay before the first retry. Later retries grow by {@link #retryMultiplier} and stop at
     * {@link #retryMaxBackoff}. A {@code Retry-After} header can extend the wait up to {@link #retryAfterMax}.
     */
    private Duration retryInitialBackoff = Duration.ofMillis(200);

    /**
     * Multiplier applied to the backoff after each retry. Must be at least 1.
     */
    private double retryMultiplier = 2.0d;

    /**
     * Upper bound for the computed exponential backoff.
     */
    private Duration retryMaxBackoff = Duration.ofSeconds(8);

    /**
     * Upper bound for honoring a {@code Retry-After} header. Larger server values are capped so a
     * single call cannot block indefinitely.
     */
    private Duration retryAfterMax = Duration.ofSeconds(30);

    /**
     * Maximum bytes buffered for one response or one SSE frame.
     */
    private DataSize maxInMemorySize = DataSize.ofMegabytes(16);

    /**
     * Maximum model calls in {@code chatWithTools} / {@code respondWithTools}, including the first call.
     */
    private int toolRoundLimit = 4;

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public Duration getRetryInitialBackoff() {
        return retryInitialBackoff;
    }

    public void setRetryInitialBackoff(Duration retryInitialBackoff) {
        this.retryInitialBackoff = retryInitialBackoff;
    }

    public double getRetryMultiplier() {
        return retryMultiplier;
    }

    public void setRetryMultiplier(double retryMultiplier) {
        this.retryMultiplier = retryMultiplier;
    }

    public Duration getRetryMaxBackoff() {
        return retryMaxBackoff;
    }

    public void setRetryMaxBackoff(Duration retryMaxBackoff) {
        this.retryMaxBackoff = retryMaxBackoff;
    }

    public Duration getRetryAfterMax() {
        return retryAfterMax;
    }

    public void setRetryAfterMax(Duration retryAfterMax) {
        this.retryAfterMax = retryAfterMax;
    }

    public DataSize getMaxInMemorySize() {
        return maxInMemorySize;
    }

    public void setMaxInMemorySize(DataSize maxInMemorySize) {
        this.maxInMemorySize = maxInMemorySize;
    }

    public int getToolRoundLimit() {
        return toolRoundLimit;
    }

    public void setToolRoundLimit(int toolRoundLimit) {
        this.toolRoundLimit = toolRoundLimit;
    }

    @Override
    public String toString() {
        return "GrokProperties{baseUrl='" + baseUrl + "', model='" + model + "', apiKey='***'"
                + ", connectTimeout=" + connectTimeout
                + ", readTimeout=" + readTimeout
                + ", maxRetries=" + maxRetries
                + ", toolRoundLimit=" + toolRoundLimit
                + "}";
    }
}
