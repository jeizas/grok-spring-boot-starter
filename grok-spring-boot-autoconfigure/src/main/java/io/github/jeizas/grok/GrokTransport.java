package io.github.jeizas.grok;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.SerializationFeature;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.http.codec.json.Jackson2JsonDecoder;
import org.springframework.http.codec.json.Jackson2JsonEncoder;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;

import io.github.jeizas.grok.autoconfigure.GrokProperties;
import io.github.jeizas.grok.exception.GrokApiException;
import io.github.jeizas.grok.exception.GrokException;
import io.github.jeizas.grok.exception.GrokStreamException;
import io.github.jeizas.grok.exception.GrokTimeoutException;
import io.github.jeizas.grok.exception.GrokTransportException;
import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

/**
 * HTTP transport for {@code https://api.x.ai/v1}. Package-private; {@link GrokClient} is the public API.
 */
final class GrokTransport {

    private static final Logger log = LoggerFactory.getLogger(GrokTransport.class);

    private final WebClient webClient;
    private final ObjectMapper mapper;
    private final ConnectionProvider connectionProvider;
    private final String baseUrl;
    private final int maxRetries;
    private final Duration readTimeout;
    private final RetryDelay retryDelay;
    private final int maxInMemory;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    GrokTransport(GrokProperties properties, ObjectMapper objectMapper, WebClient.Builder webClientBuilder) {
        this.baseUrl = normalizeBaseUrl(properties.getBaseUrl());
        this.maxRetries = properties.getMaxRetries();
        this.readTimeout = properties.getReadTimeout();
        this.retryDelay = new RetryDelay(
                properties.getRetryInitialBackoff(),
                properties.getRetryMultiplier(),
                properties.getRetryMaxBackoff(),
                properties.getRetryAfterMax());
        this.maxInMemory = toMaxBytes(properties);
        this.mapper = configure(objectMapper);
        this.connectionProvider = ConnectionProvider.builder("grok")
                .maxConnections(64)
                .pendingAcquireMaxCount(256)
                .pendingAcquireTimeout(Duration.ofSeconds(2))
                .maxIdleTime(Duration.ofSeconds(20))
                .build();
        HttpClient httpClient = HttpClient.create(connectionProvider)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, toConnectMillis(properties.getConnectTimeout()))
                .responseTimeout(readTimeout)
                .compress(true);
        WebClient.Builder builder = webClientBuilder.clone()
                .baseUrl(baseUrl)
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getApiKey().trim())
                .defaultHeader(HttpHeaders.USER_AGENT, "grok-spring-boot-starter/" + GrokClient.VERSION)
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .codecs(codecs -> {
                    codecs.defaultCodecs().maxInMemorySize(maxInMemory);
                    codecs.defaultCodecs().jackson2JsonEncoder(
                            new Jackson2JsonEncoder(mapper, MediaType.APPLICATION_JSON));
                    codecs.defaultCodecs().jackson2JsonDecoder(
                            new Jackson2JsonDecoder(mapper, MediaType.APPLICATION_JSON));
                });
        this.webClient = builder.build();
        if (baseUrl.startsWith("http://") && !isLoopback(baseUrl)) {
            log.warn("grok.base-url is not HTTPS ({}). Call the xAI API at {}.", baseUrl, GrokModels.DEFAULT_BASE_URL);
        }
    }

    ObjectMapper mapper() {
        return mapper;
    }

    Duration budget() {
        try {
            return readTimeout.multipliedBy(maxRetries + 1L)
                    .plus(retryDelay.retryAfterMax().multipliedBy(maxRetries + 1L))
                    .plusSeconds(5);
        } catch (ArithmeticException ex) {
            return Duration.ofHours(6);
        }
    }

    <T> T post(String path, Object body, Class<T> type) {
        Mono<T> call = Mono.defer(() -> exchange(path, body, type));
        try {
            T value = StreamRetry.mono(call, maxRetries, this::delayFor, this::retryable).block(budget());
            if (value == null) {
                throw new GrokException("xAI API returned an empty body from " + path);
            }
            return value;
        } catch (RuntimeException ex) {
            throw propagate(ex);
        }
    }

    Flux<SseFrame> postEvents(String path, Object body) {
        return StreamRetry.flux(Flux.defer(() -> exchangeEvents(path, body)), maxRetries, this::delayFor, this::retryable)
                .onErrorMap(this::propagate);
    }

    void destroy() {
        if (closed.compareAndSet(false, true)) {
            connectionProvider.disposeLater().block(Duration.ofSeconds(5));
        }
    }

    private <T> Mono<T> exchange(String path, Object body, Class<T> type) {
        log.debug("POST {}{}", baseUrl, path);
        return webClient.post()
                .uri(path)
                .accept(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchangeToMono(response -> {
                    if (response.statusCode().isError()) {
                        return failure(response).flatMap(Mono::error);
                    }
                    return response.bodyToMono(type)
                            .switchIfEmpty(Mono.error(new GrokException("xAI API returned an empty body from " + path)));
                });
    }

    private Flux<SseFrame> exchangeEvents(String path, Object body) {
        log.debug("POST {}{} (stream)", baseUrl, path);
        return webClient.post()
                .uri(path)
                .accept(MediaType.TEXT_EVENT_STREAM)
                .bodyValue(body)
                .exchangeToFlux(response -> {
                    if (response.statusCode().isError()) {
                        return failure(response).flatMapMany(Flux::error);
                    }
                    SseByteDecoder decoder = new SseByteDecoder(maxInMemory);
                    return response.bodyToFlux(DataBuffer.class)
                            .concatMap(buffer -> Flux.fromIterable(decoder.append(read(buffer))))
                            .concatWith(Flux.defer(() -> Flux.fromIterable(decoder.flush())));
                });
    }

    private Mono<GrokApiException> failure(org.springframework.web.reactive.function.client.ClientResponse response) {
        return response.bodyToMono(String.class)
                .defaultIfEmpty("")
                .map(body -> ApiErrors.create(
                        response.statusCode().value(),
                        response.headers().asHttpHeaders(),
                        body,
                        mapper));
    }

    private boolean retryable(Throwable ex) {
        if (find(ex, GrokStreamException.class) != null || find(ex, GrokTimeoutException.class) != null) {
            return false;
        }
        GrokApiException api = find(ex, GrokApiException.class);
        if (api != null) {
            int status = api.getStatusCode();
            return status == 408 || status == 409 || status == 425 || status == 429 || status >= 500;
        }
        if (find(ex, GrokTransportException.class) != null) {
            return true;
        }
        if (causedBy(ex, ReadTimeoutException.class) || causedBy(ex, java.util.concurrent.TimeoutException.class)) {
            return false;
        }
        return causedBy(ex, java.io.IOException.class) || causedBy(ex, WebClientRequestException.class);
    }

    private Duration delayFor(long attempt, Throwable failure) {
        GrokApiException api = find(failure, GrokApiException.class);
        Duration retryAfter = api == null ? null : api.getRetryAfter();
        return jitter(retryDelay.base(attempt, retryAfter));
    }

    private RuntimeException propagate(Throwable ex) {
        GrokException grok = find(ex, GrokException.class);
        if (grok != null) {
            return grok;
        }
        if (causedBy(ex, ReadTimeoutException.class) || causedBy(ex, java.util.concurrent.TimeoutException.class)) {
            return new GrokTimeoutException("Timed out waiting for the xAI API at " + baseUrl, ex);
        }
        if (causedBy(ex, org.springframework.core.codec.DecodingException.class)) {
            return new GrokException("Failed to decode the xAI API response", ex);
        }
        if (ex instanceof RuntimeException runtime
                && !causedBy(ex, java.io.IOException.class)
                && !(ex instanceof WebClientRequestException)) {
            return runtime;
        }
        return new GrokTransportException("Could not reach the xAI API at " + baseUrl, ex);
    }

    private static Duration jitter(Duration delay) {
        long millis = delay.toMillis();
        if (millis <= 1) {
            return Duration.ofMillis(Math.max(millis, 0));
        }
        long half = millis / 2;
        return Duration.ofMillis(half + ThreadLocalRandom.current().nextLong(half + 1));
    }

    private static byte[] read(DataBuffer buffer) {
        try {
            byte[] bytes = new byte[buffer.readableByteCount()];
            buffer.read(bytes);
            return bytes;
        } finally {
            DataBufferUtils.release(buffer);
        }
    }

    private static ObjectMapper configure(ObjectMapper source) {
        ObjectMapper mapper = (source == null ? new ObjectMapper() : source).copy();
        mapper.setDefaultPropertyInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL);
        mapper.setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
        return mapper;
    }

    private static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("grok.base-url must not be blank");
        }
        String trimmed = baseUrl.trim();
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
            throw new IllegalArgumentException("grok.base-url must start with http:// or https://");
        }
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    private static boolean isLoopback(String baseUrl) {
        String rest = baseUrl.substring(baseUrl.indexOf("://") + 3);
        return rest.startsWith("localhost") || rest.startsWith("127.0.0.1") || rest.startsWith("[::1]");
    }

    private static int toConnectMillis(Duration connectTimeout) {
        if (connectTimeout == null || connectTimeout.isZero() || connectTimeout.isNegative()) {
            throw new IllegalArgumentException("grok.connect-timeout must be positive");
        }
        long millis = connectTimeout.toMillis();
        if (millis > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return (int) millis;
    }

    private static int toMaxBytes(GrokProperties properties) {
        if (properties.getMaxInMemorySize() == null || properties.getMaxInMemorySize().toBytes() <= 0) {
            throw new IllegalArgumentException("grok.max-in-memory-size must be positive");
        }
        long bytes = properties.getMaxInMemorySize().toBytes();
        if (bytes > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return (int) bytes;
    }

    private static boolean causedBy(Throwable ex, Class<?> type) {
        return find(ex, type) != null;
    }

    private static <T> T find(Throwable ex, Class<T> type) {
        Throwable current = ex;
        for (int guard = 0; current != null && guard < 24; guard++) {
            if (type.isInstance(current)) {
                return type.cast(current);
            }
            Throwable next = current.getCause();
            if (next == current) {
                return null;
            }
            current = next;
        }
        return null;
    }

}
