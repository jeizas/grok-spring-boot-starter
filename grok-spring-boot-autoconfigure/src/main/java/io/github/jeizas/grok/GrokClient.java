package io.github.jeizas.grok;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import com.fasterxml.jackson.core.JacksonException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.web.reactive.function.client.WebClient;

import io.github.jeizas.grok.autoconfigure.GrokProperties;
import io.github.jeizas.grok.chat.ChatCompletion;
import io.github.jeizas.grok.chat.ChatCompletionChunk;
import io.github.jeizas.grok.chat.ChatCompletionRequest;
import io.github.jeizas.grok.chat.ChatMessage;
import io.github.jeizas.grok.chat.Tool;
import io.github.jeizas.grok.chat.ToolCall;
import io.github.jeizas.grok.exception.GrokException;
import io.github.jeizas.grok.exception.GrokStreamException;
import io.github.jeizas.grok.exception.GrokToolExecutionException;
import io.github.jeizas.grok.exception.GrokToolRoundLimitException;
import io.github.jeizas.grok.responses.FunctionCallOutput;
import io.github.jeizas.grok.responses.GrokResponse;
import io.github.jeizas.grok.responses.GrokResponseRequest;
import io.github.jeizas.grok.responses.ResponseStreamEvent;
import io.github.jeizas.grok.responses.ResponseTool;
import io.github.jeizas.grok.tool.GrokFunction;
import reactor.core.publisher.Flux;

/**
 * Thread-safe client for the xAI API.
 *
 * <p>Chat Completions ({@code POST /v1/chat/completions}) is the OpenAI-compatible endpoint:
 * {@link #chat(ChatCompletionRequest)} and {@link #stream(ChatCompletionRequest)}.
 * The Responses API ({@code POST /v1/responses}) is the endpoint xAI documents as the primary
 * text interface: {@link #respond(GrokResponseRequest)} and {@link #streamResponse(GrokResponseRequest)}.
 * Tool definitions are not interchangeable between the two endpoints.
 *
 * <p>{@link #chat(ChatCompletionRequest)} and the callback overloads block the calling thread.
 * Do not call them from a Reactor event-loop thread. The {@link Flux} overloads are non-blocking.
 * Retries (HTTP 408, 409, 425, 429, and 5xx, plus connection failures) run only before any
 * response body has been delivered. Read timeouts are not retried.
 */
public class GrokClient implements DisposableBean, AutoCloseable {

    /** Kept in sync with the project version. Sent as the User-Agent. */
    public static final String VERSION = "0.1.0";

    static final String CHAT_COMPLETIONS_PATH = "/chat/completions";
    static final String RESPONSES_PATH = "/responses";

    private final GrokTransport transport;
    private final ObjectMapper mapper;
    private final String defaultModel;
    private final int toolRoundLimit;

    public GrokClient(GrokProperties properties) {
        this(properties, new ObjectMapper(), WebClient.builder());
    }

    public GrokClient(GrokProperties properties, ObjectMapper objectMapper) {
        this(properties, objectMapper, WebClient.builder());
    }

    public GrokClient(GrokProperties properties, ObjectMapper objectMapper, WebClient.Builder webClientBuilder) {
        Objects.requireNonNull(properties, "properties");
        validate(properties);
        this.defaultModel = properties.getModel().trim();
        this.toolRoundLimit = properties.getToolRoundLimit();
        this.transport = new GrokTransport(properties, objectMapper, webClientBuilder);
        this.mapper = transport.mapper();
    }

    public ChatCompletion chat(String userMessage) {
        return chat(ChatCompletionRequest.builder().message(ChatMessage.user(userMessage)).build());
    }

    public ChatCompletion chat(String systemMessage, String userMessage) {
        return chat(ChatCompletionRequest.builder()
                .message(ChatMessage.system(systemMessage))
                .message(ChatMessage.user(userMessage))
                .build());
    }

    public ChatCompletion chat(ChatCompletionRequest request) {
        ChatCompletionRequest effective = applyChatDefaults(request).withStream(false);
        return transport.post(CHAT_COMPLETIONS_PATH, effective, ChatCompletion.class);
    }

    /**
     * Sends {@code request} and parses the assistant text as {@code type}.
     * Set {@link io.github.jeizas.grok.chat.ResponseFormat} on the request when the model must follow a schema.
     */
    public <T> T chat(ChatCompletionRequest request, Class<T> type) {
        Objects.requireNonNull(type, "type");
        String content = chat(request).content();
        if (content == null || content.isBlank()) {
            throw new GrokException("Model returned no content to parse as " + type.getSimpleName());
        }
        try {
            return mapper.readValue(content, type);
        } catch (JacksonException ex) {
            throw new GrokException("Failed to parse model output as " + type.getSimpleName(), ex);
        }
    }

    public Flux<ChatCompletionChunk> stream(ChatCompletionRequest request) {
        ChatCompletionRequest effective = applyChatDefaults(request).withStream(true);
        return transport.postEvents(CHAT_COMPLETIONS_PATH, effective)
                .takeUntil(GrokClient::isTerminalChatFrame)
                .filter(frame -> !isTerminalChatFrame(frame))
                .map(this::toChunk);
    }

    /** Blocks until the stream finishes and forwards each chunk to {@code consumer}. */
    public void stream(ChatCompletionRequest request, Consumer<ChatCompletionChunk> consumer) {
        Objects.requireNonNull(consumer, "consumer");
        stream(request).doOnNext(consumer).blockLast(transport.budget());
    }

    public ChatCompletion chatWithTools(ChatCompletionRequest request, List<GrokFunction> functions) {
        return chatWithTools(request, functions, toolRoundLimit);
    }

    /**
     * Calls the model, runs every requested tool, and repeats until the model stops or {@code maxRounds}
     * model calls have been made. {@code maxRounds} counts model calls, not individual tool invocations.
     */
    public ChatCompletion chatWithTools(ChatCompletionRequest request, List<GrokFunction> functions, int maxRounds) {
        if (maxRounds < 1) {
            throw new IllegalArgumentException("maxRounds must be at least 1");
        }
        ChatCompletionRequest prepared = applyChatDefaults(request);
        Map<String, GrokFunction> byName = index(functions);
        List<Tool> tools = prepared.getTools();
        if (tools == null || tools.isEmpty()) {
            tools = byName.values().stream().map(GrokFunction::toTool).toList();
        }
        List<ChatMessage> messages = new ArrayList<>(prepared.getMessages());
        ChatCompletionRequest next = prepared.toBuilder().tools(tools).messages(messages).build();
        ChatCompletion completion = null;
        for (int round = 1; round <= maxRounds; round++) {
            completion = chat(next);
            List<ToolCall> calls = completion.toolCalls();
            if (calls.isEmpty()) {
                return completion;
            }
            if (round == maxRounds) {
                throw new GrokToolRoundLimitException(
                        "Model was still requesting tool calls after " + maxRounds + " round(s)", completion);
            }
            ChatMessage assistant = completion.firstMessage();
            messages.add(assistant == null ? ChatMessage.assistantToolCalls(calls) : assistant);
            for (ToolCall call : calls) {
                messages.add(executeChatTool(byName, call));
            }
            next = next.toBuilder().messages(messages).build();
        }
        return completion;
    }

    public GrokResponse respond(String input) {
        return respond(GrokResponseRequest.builder().input(input).build());
    }

    public GrokResponse respond(GrokResponseRequest request) {
        GrokResponseRequest effective = applyResponseDefaults(request).withStream(false);
        return transport.post(RESPONSES_PATH, effective, GrokResponse.class);
    }

    public <T> T respond(GrokResponseRequest request, Class<T> type) {
        Objects.requireNonNull(type, "type");
        String text = respond(request).text();
        if (text == null || text.isBlank()) {
            throw new GrokException("Model returned no text to parse as " + type.getSimpleName());
        }
        try {
            return mapper.readValue(text, type);
        } catch (JacksonException ex) {
            throw new GrokException("Failed to parse model output as " + type.getSimpleName(), ex);
        }
    }

    public Flux<ResponseStreamEvent> streamResponse(GrokResponseRequest request) {
        GrokResponseRequest effective = applyResponseDefaults(request).withStream(true);
        return transport.postEvents(RESPONSES_PATH, effective)
                .map(this::toEvent)
                .takeUntil(ResponseStreamEvent::completed);
    }

    /** Blocks until {@code response.completed} and forwards each event to {@code consumer}. */
    public void streamResponse(GrokResponseRequest request, Consumer<ResponseStreamEvent> consumer) {
        Objects.requireNonNull(consumer, "consumer");
        streamResponse(request).doOnNext(consumer).blockLast(transport.budget());
    }

    public GrokResponse respondWithTools(GrokResponseRequest request, List<GrokFunction> functions) {
        return respondWithTools(request, functions, toolRoundLimit);
    }

    /**
     * Responses API tool loop. Follow-up calls send {@code function_call_output} items and
     * {@code previous_response_id}, which is the shape documented for this endpoint.
     * {@code instructions} is omitted on follow-up calls because the API rejects it together
     * with {@code previous_response_id}.
     */
    public GrokResponse respondWithTools(GrokResponseRequest request, List<GrokFunction> functions, int maxRounds) {
        if (maxRounds < 1) {
            throw new IllegalArgumentException("maxRounds must be at least 1");
        }
        GrokResponseRequest prepared = applyResponseDefaults(request);
        Map<String, GrokFunction> byName = index(functions);
        List<ResponseTool> tools = prepared.getTools();
        if (tools == null || tools.isEmpty()) {
            tools = byName.values().stream().map(GrokFunction::toResponseTool).toList();
        }
        GrokResponseRequest next = prepared.toBuilder().tools(tools).build();
        GrokResponse response = null;
        for (int round = 1; round <= maxRounds; round++) {
            response = respond(next);
            List<GrokResponse.OutputItem> calls = response.functionCalls();
            if (calls.isEmpty()) {
                return response;
            }
            if (round == maxRounds) {
                throw new GrokToolRoundLimitException(
                        "Model was still requesting tool calls after " + maxRounds + " round(s)", response);
            }
            List<FunctionCallOutput> outputs = new ArrayList<>();
            for (GrokResponse.OutputItem call : calls) {
                outputs.add(executeResponseTool(byName, call));
            }
            next = GrokResponseRequest.builder()
                    .model(response.model() == null ? defaultModel : response.model())
                    .previousResponseId(response.id())
                    .input(outputs)
                    .tools(tools)
                    .text(prepared.getText())
                    .toolChoice(prepared.getToolChoice())
                    .parallelToolCalls(prepared.getParallelToolCalls())
                    .temperature(prepared.getTemperature())
                    .topP(prepared.getTopP())
                    .maxOutputTokens(prepared.getMaxOutputTokens())
                    .reasoning(prepared.getReasoning())
                    .build();
        }
        return response;
    }

    @Override
    public void destroy() {
        transport.destroy();
    }

    @Override
    public void close() {
        destroy();
    }

    private ChatCompletionRequest applyChatDefaults(ChatCompletionRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.getMessages() == null || request.getMessages().isEmpty()) {
            throw new IllegalArgumentException("messages must not be empty");
        }
        if (request.getModel() == null || request.getModel().isBlank()) {
            return request.toBuilder().model(defaultModel).build();
        }
        return request;
    }

    private GrokResponseRequest applyResponseDefaults(GrokResponseRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.getInput() == null) {
            throw new IllegalArgumentException("input must not be null");
        }
        if (request.getInput() instanceof String text && text.isBlank()) {
            throw new IllegalArgumentException("input must not be blank");
        }
        if (request.getInput() instanceof List<?> list && list.isEmpty()) {
            throw new IllegalArgumentException("input must not be empty");
        }
        if (request.getModel() == null || request.getModel().isBlank()) {
            return request.toBuilder().model(defaultModel).build();
        }
        return request;
    }

    private ChatCompletionChunk toChunk(SseFrame frame) {
        try {
            return mapper.readValue(frame.data(), ChatCompletionChunk.class);
        } catch (JacksonException ex) {
            throw new GrokStreamException("Failed to parse a chat completion chunk", ex);
        }
    }

    private ResponseStreamEvent toEvent(SseFrame frame) {
        String data = frame.data();
        if (data == null || data.isBlank()) {
            return new ResponseStreamEvent(frame.event(), frame.event(), null, null);
        }
        try {
            JsonNode payload = mapper.readTree(data);
            String type = payload.hasNonNull("type") ? payload.get("type").asText() : frame.event();
            String delta = payload.hasNonNull("delta") ? payload.get("delta").asText() : null;
            return new ResponseStreamEvent(frame.event(), type, delta, payload);
        } catch (JacksonException ex) {
            throw new GrokStreamException("Failed to parse a Responses API event", ex);
        }
    }

    private static boolean isTerminalChatFrame(SseFrame frame) {
        return frame.data() != null && "[DONE]".equals(frame.data().trim());
    }

    private static ChatMessage executeChatTool(Map<String, GrokFunction> byName, ToolCall call) {
        String name = call.function() == null ? null : call.function().name();
        if (call.id() == null || call.id().isBlank()) {
            throw new GrokToolExecutionException(name, "Tool call is missing an id");
        }
        GrokFunction function = name == null ? null : byName.get(name);
        if (function == null) {
            throw new GrokToolExecutionException(name, "No handler registered for tool '" + name + "'");
        }
        String arguments = call.function().arguments() == null ? "{}" : call.function().arguments();
        try {
            String result = function.execute(arguments);
            return ChatMessage.tool(call.id(), result == null ? "null" : result);
        } catch (GrokToolExecutionException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new GrokToolExecutionException(name, "Tool '" + name + "' failed", ex);
        }
    }

    private static FunctionCallOutput executeResponseTool(Map<String, GrokFunction> byName, GrokResponse.OutputItem call) {
        if (call.callId() == null || call.callId().isBlank()) {
            throw new GrokToolExecutionException(call.name(), "Function call is missing call_id");
        }
        GrokFunction function = call.name() == null ? null : byName.get(call.name());
        if (function == null) {
            throw new GrokToolExecutionException(call.name(), "No handler registered for tool '" + call.name() + "'");
        }
        String arguments = call.arguments() == null ? "{}" : call.arguments();
        try {
            String result = function.execute(arguments);
            return new FunctionCallOutput(call.callId(), result == null ? "null" : result);
        } catch (GrokToolExecutionException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new GrokToolExecutionException(call.name(), "Tool '" + call.name() + "' failed", ex);
        }
    }

    private static Map<String, GrokFunction> index(List<GrokFunction> functions) {
        if (functions == null || functions.isEmpty()) {
            throw new IllegalArgumentException("functions must not be empty");
        }
        Map<String, GrokFunction> byName = new LinkedHashMap<>();
        for (GrokFunction function : functions) {
            if (function == null || function.name() == null || function.name().isBlank()) {
                throw new IllegalArgumentException("function name must not be blank");
            }
            if (byName.put(function.name(), function) != null) {
                throw new IllegalArgumentException("Duplicate function name: " + function.name());
            }
        }
        return byName;
    }

    private static void validate(GrokProperties properties) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            throw new IllegalArgumentException("grok.api-key must not be blank");
        }
        if (properties.getModel() == null || properties.getModel().isBlank()) {
            throw new IllegalArgumentException("grok.model must not be blank");
        }
        if (properties.getMaxRetries() < 0) {
            throw new IllegalArgumentException("grok.max-retries must be >= 0");
        }
        if (properties.getReadTimeout() == null || properties.getReadTimeout().isZero()
                || properties.getReadTimeout().isNegative()) {
            throw new IllegalArgumentException("grok.read-timeout must be positive");
        }
        if (properties.getToolRoundLimit() < 1) {
            throw new IllegalArgumentException("grok.tool-round-limit must be >= 1");
        }
    }
}
