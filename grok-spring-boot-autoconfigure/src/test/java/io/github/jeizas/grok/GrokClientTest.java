package io.github.jeizas.grok;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import io.github.jeizas.grok.autoconfigure.GrokProperties;
import io.github.jeizas.grok.chat.ChatCompletion;
import io.github.jeizas.grok.chat.ChatCompletionChunk;
import io.github.jeizas.grok.chat.ChatCompletionRequest;
import io.github.jeizas.grok.chat.ChatMessage;
import io.github.jeizas.grok.chat.ChatToolChoice;
import io.github.jeizas.grok.chat.ResponseFormat;
import io.github.jeizas.grok.chat.Tool;
import io.github.jeizas.grok.exception.GrokAuthenticationException;
import io.github.jeizas.grok.exception.GrokApiException;
import io.github.jeizas.grok.exception.GrokRateLimitException;
import io.github.jeizas.grok.exception.GrokStreamException;
import io.github.jeizas.grok.exception.GrokToolExecutionException;
import io.github.jeizas.grok.exception.GrokToolRoundLimitException;
import io.github.jeizas.grok.exception.GrokTransportException;
import io.github.jeizas.grok.responses.GrokResponse;
import io.github.jeizas.grok.responses.GrokResponseRequest;
import io.github.jeizas.grok.responses.ResponseStreamEvent;
import io.github.jeizas.grok.responses.ResponseText;
import io.github.jeizas.grok.responses.ResponseTool;
import io.github.jeizas.grok.responses.ResponsesToolChoice;
import io.github.jeizas.grok.tool.GrokFunction;
import okhttp3.mockwebserver.Dispatcher;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

@Timeout(20)
class GrokClientTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static final String CHAT_OK = """
            {
              "id": "chatcmpl-1",
              "object": "chat.completion",
              "created": 1739301120,
              "model": "grok-4.7",
              "choices": [{
                "index": 0,
                "message": {"role": "assistant", "content": "2 + 2 equals 4.", "refusal": null},
                "finish_reason": "stop"
              }],
              "usage": {
                "prompt_tokens": 41,
                "completion_tokens": 9,
                "total_tokens": 50,
                "prompt_tokens_details": {"text_tokens": 41, "cached_tokens": 0},
                "completion_tokens_details": {"reasoning_tokens": 2}
              },
              "system_fingerprint": "fp_test"
            }
            """;

    private static final String CHAT_TOOL = """
            {
              "id": "chatcmpl-tool",
              "object": "chat.completion",
              "created": 1739301120,
              "model": "grok-4.7",
              "choices": [{
                "index": 0,
                "message": {
                  "role": "assistant",
                  "content": null,
                  "tool_calls": [{
                    "id": "call_1",
                    "type": "function",
                    "function": {"name": "get_temperature", "arguments": "{\\"location\\":\\"San Francisco\\"}"}
                  }]
                },
                "finish_reason": "tool_calls"
              }]
            }
            """;

    private static final String CHAT_AFTER_TOOL = """
            {
              "id": "chatcmpl-2",
              "object": "chat.completion",
              "created": 1739301121,
              "model": "grok-4.7",
              "choices": [{
                "index": 0,
                "message": {"role": "assistant", "content": "It is 59 F in San Francisco."},
                "finish_reason": "stop"
              }]
            }
            """;

    private final MockWebServer server = new MockWebServer();
    private GrokClient client;

    @AfterEach
    void tearDown() throws IOException {
        if (client != null) {
            client.close();
        }
        server.close();
    }

    @Test
    void chatSendsBearerTokenAndParsesCompletion() throws Exception {
        server.enqueue(json(CHAT_OK));
        client = client(2);
        ChatCompletion completion = client.chat("What is 2 + 2?");

        assertThat(completion.content()).isEqualTo("2 + 2 equals 4.");
        assertThat(completion.finishReason()).isEqualTo("stop");
        assertThat(completion.usage().totalTokens()).isEqualTo(50);
        assertThat(completion.usage().promptTokensDetails().textTokens()).isEqualTo(41);
        assertThat(completion.usage().completionTokensDetails().reasoningTokens()).isEqualTo(2);

        RecordedRequest request = server.takeRequest();
        assertThat(request.getPath()).isEqualTo("/chat/completions");
        assertThat(request.getHeader("Authorization")).isEqualTo("Bearer test-key");
        assertThat(request.getHeader("Content-Type")).startsWith("application/json");
        assertThat(request.getHeader("User-Agent")).contains("grok-spring-boot-starter");
        JsonNode body = JSON.readTree(request.getBody().readUtf8());
        assertThat(body.get("model").asText()).isEqualTo("grok-4.7");
        assertThat(body.get("stream").asBoolean()).isFalse();
        assertThat(body.get("messages").get(0).get("role").asText()).isEqualTo("user");
        assertThat(body.toString()).doesNotContain("test-key");
    }

    @Test
    void explicitModelOverridesTheDefault() throws Exception {
        server.enqueue(json(CHAT_OK));
        client = client(0);
        client.chat(ChatCompletionRequest.builder()
                .model("grok-4.3")
                .message(ChatMessage.user("hi"))
                .build());
        JsonNode body = JSON.readTree(server.takeRequest().getBody().readUtf8());
        assertThat(body.get("model").asText()).isEqualTo("grok-4.3");
    }

    @Test
    void authenticationFailureIsNotRetried() {
        server.enqueue(json(401, """
                {"error":{"message":"Incorrect API key provided","type":"invalid_request_error","code":"invalid_api_key"}}
                """));
        client = client(2);
        assertThatThrownBy(() -> client.chat("hi"))
                .isInstanceOf(GrokAuthenticationException.class)
                .hasMessageContaining("Incorrect API key provided")
                .satisfies(ex -> {
                    GrokAuthenticationException auth = (GrokAuthenticationException) ex;
                    assertThat(auth.getStatusCode()).isEqualTo(401);
                    assertThat(auth.getErrorCode()).isEqualTo("invalid_api_key");
                });
        assertThat(server.getRequestCount()).isEqualTo(1);
    }

    @Test
    void rateLimitExposesRetryAfterWithoutRetryingWhenDisabled() {
        server.enqueue(new MockResponse()
                .setResponseCode(429)
                .setHeader("Retry-After", "2")
                .setHeader("Content-Type", "application/json")
                .setBody("{\"error\":\"rate limit\"}"));
        client = client(0);
        assertThatThrownBy(() -> client.chat("hi"))
                .isInstanceOf(GrokRateLimitException.class)
                .satisfies(ex -> assertThat(((GrokRateLimitException) ex).getRetryAfter()).isEqualTo(Duration.ofSeconds(2)));
        assertThat(server.getRequestCount()).isEqualTo(1);
    }

    @Test
    void serverErrorIsRetriedThenSucceeds() {
        server.enqueue(json(500, "{\"error\":{\"message\":\"unavailable\"}}"));
        server.enqueue(json(CHAT_OK));
        client = client(2);
        assertThat(client.chat("hi").content()).contains("4");
        assertThat(server.getRequestCount()).isEqualTo(2);
    }

    @Test
    void clientErrorIsNotRetried() {
        server.enqueue(json(400, "{\"error\":{\"message\":\"model not found\",\"code\":\"model_not_found\"}}"));
        client = client(2);
        assertThatThrownBy(() -> client.chat("hi"))
                .isInstanceOf(GrokApiException.class)
                .isNotInstanceOf(GrokAuthenticationException.class)
                .hasMessageContaining("model not found");
        assertThat(server.getRequestCount()).isEqualTo(1);
    }

    @Test
    void chatSerializesNestedToolsAndJsonSchema() throws Exception {
        server.enqueue(json("""
                {"id":"s","object":"chat.completion","created":1,"model":"grok-4.7",
                 "choices":[{"index":0,"message":{"role":"assistant","content":"{\\"answer\\":\\"4\\"}"},"finish_reason":"stop"}]}
                """));
        client = client(0);
        Map<String, Object> parameters = Map.of(
                "type", "object",
                "properties", Map.of("location", Map.of("type", "string")),
                "required", List.of("location"));
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of("answer", Map.of("type", "string")),
                "required", List.of("answer"),
                "additionalProperties", false);
        record Answer(String answer) {
        }
        Answer answer = client.chat(ChatCompletionRequest.builder()
                .message(ChatMessage.user("2+2"))
                .tool(Tool.function("get_temperature", "Temperature for a city", parameters))
                .toolChoice(ChatToolChoice.function("get_temperature"))
                .responseFormat(ResponseFormat.jsonSchema("answer", schema))
                .parallelToolCalls(false)
                .build(), Answer.class);

        assertThat(answer.answer()).isEqualTo("4");
        JsonNode body = JSON.readTree(server.takeRequest().getBody().readUtf8());
        JsonNode tool = body.get("tools").get(0);
        assertThat(tool.get("type").asText()).isEqualTo("function");
        assertThat(tool.get("function").get("name").asText()).isEqualTo("get_temperature");
        assertThat(tool.has("name")).isFalse();
        assertThat(body.get("tool_choice").get("function").get("name").asText()).isEqualTo("get_temperature");
        assertThat(body.get("response_format").get("type").asText()).isEqualTo("json_schema");
        assertThat(body.get("response_format").get("json_schema").get("name").asText()).isEqualTo("answer");
        assertThat(body.get("response_format").get("json_schema").get("strict").asBoolean()).isTrue();
        assertThat(body.get("parallel_tool_calls").asBoolean()).isFalse();
    }

    @Test
    void streamParsesSseDeltasAndStopsAtDone() {
        server.enqueue(sse("""
                data: {"id":"1","object":"chat.completion.chunk","created":1,"model":"grok-4.7","choices":[{"index":0,"delta":{"role":"assistant","content":"Hello"}}]}

                data: {"id":"1","object":"chat.completion.chunk","created":1,"model":"grok-4.7","choices":[{"index":0,"delta":{"content":" 你好"}}]}

                data: {"id":"1","object":"chat.completion.chunk","created":1,"model":"grok-4.7","choices":[{"index":0,"delta":{},"finish_reason":"stop"}],"usage":{"prompt_tokens":3,"completion_tokens":2,"total_tokens":5}}

                data: [DONE]

                """));
        client = client(0);
        StringBuilder text = new StringBuilder();
        client.stream(ChatCompletionRequest.builder().message(ChatMessage.user("hi")).build(), chunk -> {
            if (chunk.deltaContent() != null) {
                text.append(chunk.deltaContent());
            }
        });
        assertThat(text.toString()).isEqualTo("Hello 你好");
        JsonNode body = bodyOf(server);
        assertThat(body.get("stream").asBoolean()).isTrue();
        assertThat(body.get("stream_options").get("include_usage").asBoolean()).isTrue();
    }

    @Test
    void malformedStreamChunkFails() {
        server.enqueue(sse("data: {not-json}\n\n"));
        client = client(0);
        assertThatThrownBy(() -> client.stream(
                ChatCompletionRequest.builder().message(ChatMessage.user("hi")).build(),
                chunk -> {
                }))
                .isInstanceOf(GrokStreamException.class);
    }

    @Test
    void streamRetriesHttpErrorBeforeTheFirstChunk() {
        server.enqueue(json(503, "{\"error\":{\"message\":\"busy\"}}"));
        server.enqueue(sse("""
                data: {"id":"1","object":"chat.completion.chunk","created":1,"model":"grok-4.7","choices":[{"index":0,"delta":{"content":"ok"}}]}

                data: [DONE]

                """));
        client = client(1);
        List<ChatCompletionChunk> chunks = client.stream(
                ChatCompletionRequest.builder().message(ChatMessage.user("hi")).build()).collectList().block();
        assertThat(chunks).isNotNull();
        assertThat(chunks.get(0).deltaContent()).isEqualTo("ok");
        assertThat(server.getRequestCount()).isEqualTo(2);
    }

    @Test
    void toolLoopPostsTheToolResultAndStops() throws Exception {
        server.enqueue(json(CHAT_TOOL));
        server.enqueue(json(CHAT_AFTER_TOOL));
        client = client(0);
        GrokFunction temperature = GrokFunction.of(
                "get_temperature",
                "Get current temperature for a location",
                Map.of("type", "object", "properties", Map.of("location", Map.of("type", "string")),
                        "required", List.of("location")),
                arguments -> "{\"temperature\":59,\"unit\":\"fahrenheit\"}");

        ChatCompletion completion = client.chatWithTools(
                ChatCompletionRequest.builder().message(ChatMessage.user("Temperature in San Francisco?")).build(),
                List.of(temperature));

        assertThat(completion.content()).contains("59");
        server.takeRequest();
        JsonNode followUp = JSON.readTree(server.takeRequest().getBody().readUtf8());
        JsonNode messages = followUp.get("messages");
        assertThat(messages).hasSize(3);
        assertThat(messages.get(1).get("role").asText()).isEqualTo("assistant");
        assertThat(messages.get(1).get("tool_calls").get(0).get("id").asText()).isEqualTo("call_1");
        assertThat(messages.get(2).get("role").asText()).isEqualTo("tool");
        assertThat(messages.get(2).get("tool_call_id").asText()).isEqualTo("call_1");
        assertThat(messages.get(2).get("content").asText()).contains("59");
    }

    @Test
    void unknownToolFailsTheLoop() {
        server.enqueue(json(CHAT_TOOL));
        client = client(0);
        GrokFunction other = GrokFunction.of("other", "nope", Map.of("type", "object", "properties", Map.of()), args -> "{}");
        assertThatThrownBy(() -> client.chatWithTools(
                ChatCompletionRequest.builder().message(ChatMessage.user("hi")).build(),
                List.of(other)))
                .isInstanceOf(GrokToolExecutionException.class)
                .hasMessageContaining("get_temperature");
    }

    @Test
    void toolRoundLimitKeepsTheLastCompletion() {
        server.enqueue(json(CHAT_TOOL));
        client = client(0);
        GrokFunction temperature = GrokFunction.of(
                "get_temperature", "temp", Map.of("type", "object", "properties", Map.of()), args -> "{}");
        assertThatThrownBy(() -> client.chatWithTools(
                ChatCompletionRequest.builder().message(ChatMessage.user("hi")).build(),
                List.of(temperature),
                1))
                .isInstanceOf(GrokToolRoundLimitException.class)
                .satisfies(ex -> assertThat(((GrokToolRoundLimitException) ex).getLastResponse(ChatCompletion.class).toolCalls())
                        .hasSize(1));
    }

    @Test
    void responsesApiUsesFlatToolsAndReadsOutputText() throws Exception {
        server.enqueue(json("""
                {
                  "id": "resp_1",
                  "object": "response",
                  "status": "completed",
                  "model": "grok-4.7",
                  "created_at": 1754475266,
                  "output": [{
                    "type": "message",
                    "role": "assistant",
                    "content": [{"type": "output_text", "text": "101 multiplied by 3 is 303."}]
                  }],
                  "usage": {"input_tokens": 12, "output_tokens": 9, "total_tokens": 21}
                }
                """));
        client = client(0);
        GrokResponse response = client.respond(GrokResponseRequest.builder()
                .input("What is 101*3?")
                .tool(ResponseTool.function("get_temperature", "Temperature", Map.of("type", "object", "properties", Map.of())))
                .toolChoice(ResponsesToolChoice.function("get_temperature"))
                .text(ResponseText.jsonSchema("answer", Map.of("type", "object", "properties", Map.of("answer", Map.of("type", "string")))))
                .build());
        assertThat(response.text()).isEqualTo("101 multiplied by 3 is 303.");
        assertThat(response.usage().inputTokens()).isEqualTo(12);

        RecordedRequest recorded = server.takeRequest();
        assertThat(recorded.getPath()).isEqualTo("/responses");
        JsonNode body = JSON.readTree(recorded.getBody().readUtf8());
        JsonNode tool = body.get("tools").get(0);
        assertThat(tool.get("name").asText()).isEqualTo("get_temperature");
        assertThat(tool.has("function")).isFalse();
        assertThat(body.get("tool_choice").get("name").asText()).isEqualTo("get_temperature");
        assertThat(body.get("tool_choice").has("function")).isFalse();
        assertThat(body.get("text").get("format").get("type").asText()).isEqualTo("json_schema");
        assertThat(body.get("text").get("format").get("name").asText()).isEqualTo("answer");
        assertThat(body.has("response_format")).isFalse();
    }

    @Test
    void responsesStreamEndsOnCompletedEvent() {
        server.enqueue(sse("""
                event: response.output_text.delta
                data: {"type":"response.output_text.delta","delta":"Neural"}

                event: response.completed
                data: {"type":"response.completed","response":{"id":"resp_9","object":"response","status":"completed","model":"grok-4.7","output":[{"type":"message","content":[{"type":"output_text","text":"Neural"}]}]}}

                """));
        client = client(0);
        List<ResponseStreamEvent> events = client.streamResponse(
                GrokResponseRequest.builder().input("Explain.").build()).collectList().block();
        assertThat(events).hasSize(2);
        assertThat(events.get(0).textDelta()).isTrue();
        assertThat(events.get(0).delta()).isEqualTo("Neural");
        assertThat(events.get(1).completed()).isTrue();
        assertThat(events.get(1).response().text()).isEqualTo("Neural");
    }

    @Test
    void responsesToolLoopSendsFunctionCallOutput() throws Exception {
        server.enqueue(json("""
                {"id":"resp_a","object":"response","status":"completed","model":"grok-4.7",
                 "output":[{"type":"function_call","call_id":"call_9","name":"get_temperature","arguments":"{}"}]}
                """));
        server.enqueue(json("""
                {"id":"resp_b","object":"response","status":"completed","model":"grok-4.7",
                 "output":[{"type":"message","role":"assistant","content":[{"type":"output_text","text":"59 F"}]}]}
                """));
        client = client(0);
        GrokFunction temperature = GrokFunction.of(
                "get_temperature", "temp", Map.of("type", "object", "properties", Map.of()), args -> "{\"temperature\":59}");
        GrokResponse response = client.respondWithTools(
                GrokResponseRequest.builder().input("Weather?").build(), List.of(temperature));
        assertThat(response.requireText()).isEqualTo("59 F");
        server.takeRequest();
        JsonNode followUp = JSON.readTree(server.takeRequest().getBody().readUtf8());
        assertThat(followUp.get("previous_response_id").asText()).isEqualTo("resp_a");
        assertThat(followUp.get("input").get(0).get("type").asText()).isEqualTo("function_call_output");
        assertThat(followUp.get("input").get(0).get("call_id").asText()).isEqualTo("call_9");
        assertThat(followUp.get("input").get(0).get("output").asText()).contains("59");
        assertThat(followUp.has("instructions")).isFalse();
    }

    @Test
    void unreachableApiBecomesTransportException() throws IOException {
        client = client(0);
        server.shutdown();
        assertThatThrownBy(() -> client.chat("hi")).isInstanceOf(GrokTransportException.class);
    }

    @Test
    void retriesStopWhenTheBudgetIsExhausted() {
        AtomicInteger calls = new AtomicInteger();
        server.setDispatcher(new Dispatcher() {
            @Override
            public MockResponse dispatch(RecordedRequest request) {
                calls.incrementAndGet();
                return json(500, "{\"error\":{\"message\":\"down\"}}");
            }
        });
        client = client(2);
        assertThatThrownBy(() -> client.chat("hi"))
                .isInstanceOf(GrokApiException.class)
                .hasMessageContaining("down");
        assertThat(calls.get()).isEqualTo(3);
    }

    private GrokClient client(int maxRetries) {
        try {
            server.start();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
        GrokProperties properties = new GrokProperties();
        properties.setApiKey("test-key");
        properties.setBaseUrl(server.url("/").toString());
        properties.setModel("grok-4.7");
        properties.setConnectTimeout(Duration.ofMillis(500));
        properties.setReadTimeout(Duration.ofSeconds(3));
        properties.setMaxRetries(maxRetries);
        properties.setRetryInitialBackoff(Duration.ofMillis(1));
        properties.setRetryMultiplier(1.0d);
        properties.setRetryMaxBackoff(Duration.ofMillis(5));
        properties.setRetryAfterMax(Duration.ofMillis(50));
        client = new GrokClient(properties);
        return client;
    }

    private static MockResponse json(String body) {
        return json(200, body);
    }

    private static MockResponse json(int status, String body) {
        return new MockResponse()
                .setResponseCode(status)
                .setHeader("Content-Type", "application/json")
                .setBody(body);
    }

    private static MockResponse sse(String body) {
        return new MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "text/event-stream")
                .setBody(body);
    }

    private static JsonNode bodyOf(MockWebServer server) {
        try {
            return JSON.readTree(server.takeRequest().getBody().readUtf8());
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
